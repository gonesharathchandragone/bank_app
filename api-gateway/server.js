const express = require('express');
const jwt = require('jsonwebtoken');
const client = require('prom-client');
const { createProxyMiddleware } = require('http-proxy-middleware');

const PORT = process.env.PORT || 8080;
const JWT_SECRET = process.env.JWT_SECRET || 'change-me-change-me-change-me-1234';
const AUTH_URL = process.env.AUTH_SERVICE_URL || 'http://localhost:8081';
const ACCOUNT_URL = process.env.ACCOUNT_SERVICE_URL || 'http://localhost:8082';
const TRANSACTION_URL = process.env.TRANSACTION_SERVICE_URL || 'http://localhost:8083';
const NOTIFICATION_URL = process.env.NOTIFICATION_SERVICE_URL || 'http://localhost:8084';

const app = express();
app.disable('x-powered-by');
// NOTE: no body parser here - request bodies are streamed straight to the services.

// ---- Prometheus metrics ----
const register = new client.Registry();
client.collectDefaultMetrics({ register });
const httpDuration = new client.Histogram({
  name: 'http_request_duration_seconds',
  help: 'Duration of HTTP requests handled by the gateway',
  labelNames: ['method', 'route', 'status'],
  buckets: [0.01, 0.05, 0.1, 0.3, 0.5, 1, 2, 5],
  registers: [register],
});

const KNOWN_ROUTES = ['/api/auth', '/api/accounts', '/api/transactions', '/api/notifications', '/health', '/metrics'];
// Unknown paths share one label so a client cannot create unlimited metric series.
function routeLabel(path) {
  return KNOWN_ROUTES.find((p) => path === p || path.startsWith(p + '/')) || 'other';
}

app.use((req, res, next) => {
  const end = httpDuration.startTimer();
  res.on('finish', () => end({ method: req.method, route: routeLabel(req.path), status: res.statusCode }));
  next();
});

app.get('/health', (_req, res) => res.json({ status: 'UP' }));
app.get('/metrics', async (_req, res) => {
  res.set('Content-Type', register.contentType);
  res.end(await register.metrics());
});

// ---- Authentication ----
// Verify the JWT and pass the user id downstream. Any client-supplied X-User-Id is overwritten.
function requireAuth(req, res, next) {
  const header = req.headers.authorization || '';
  const token = header.startsWith('Bearer ') ? header.slice(7) : null;
  if (!token) return res.status(401).json({ message: 'Missing token' });
  try {
    const payload = jwt.verify(token, JWT_SECRET, { algorithms: ['HS256'] });
    req.headers['x-user-id'] = String(payload.sub);
    next();
  } catch (_e) {
    res.status(401).json({ message: 'Invalid or expired token' });
  }
}

const route = (prefix, target, rewriteTo) =>
  createProxyMiddleware({
    target,
    changeOrigin: true,
    pathFilter: prefix,
    pathRewrite: { [`^${prefix}`]: rewriteTo },
  });

app.use(['/api/accounts', '/api/transactions', '/api/notifications'], requireAuth);

app.use(route('/api/auth', AUTH_URL, '/auth'));
app.use(route('/api/accounts', ACCOUNT_URL, '/accounts'));
app.use(route('/api/transactions', TRANSACTION_URL, '/transactions'));
app.use(route('/api/notifications', NOTIFICATION_URL, '/notifications'));

app.use((_req, res) => res.status(404).json({ message: 'Not found' }));

module.exports = { app };

if (require.main === module) {
  const server = app.listen(PORT, () => console.log(`api-gateway listening on ${PORT}`));
  // Graceful shutdown so rolling updates do not drop in-flight requests.
  process.on('SIGTERM', () => {
    console.log('SIGTERM received, shutting down');
    server.close(() => process.exit(0));
    setTimeout(() => process.exit(1), 20000).unref();
  });
}
