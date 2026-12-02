process.env.JWT_SECRET = 'gateway-test-secret-gateway-test-secret-1';

const { test, before, after } = require('node:test');
const assert = require('node:assert');
const jwt = require('jsonwebtoken');
const { app } = require('../server');

let server;
let base;

before(async () => {
  server = app.listen(0);
  await new Promise((resolve) => server.once('listening', resolve));
  base = `http://127.0.0.1:${server.address().port}`;
});

after(() => {
  server.closeAllConnections();
  server.close();
});

const sign = (opts = {}, secret = process.env.JWT_SECRET) =>
  jwt.sign({ sub: '7' }, secret, { algorithm: 'HS256', expiresIn: '1h', ...opts });

test('health endpoint reports UP', async () => {
  const res = await fetch(`${base}/health`);
  assert.strictEqual(res.status, 200);
  assert.deepStrictEqual(await res.json(), { status: 'UP' });
});

test('metrics endpoint exposes prometheus data', async () => {
  await fetch(`${base}/health`);
  const res = await fetch(`${base}/metrics`);
  assert.strictEqual(res.status, 200);
  const text = await res.text();
  assert.match(text, /http_request_duration_seconds/);
  assert.match(text, /process_cpu_user_seconds_total/);
});

test('unknown route returns 404', async () => {
  const res = await fetch(`${base}/nope`);
  assert.strictEqual(res.status, 404);
});

for (const path of ['/api/accounts', '/api/transactions', '/api/notifications']) {
  test(`${path} without a token is rejected`, async () => {
    const res = await fetch(`${base}${path}`);
    assert.strictEqual(res.status, 401);
    assert.match((await res.json()).message, /Missing token/);
  });
}

test('garbage token is rejected', async () => {
  const res = await fetch(`${base}/api/accounts`, { headers: { Authorization: 'Bearer not-a-jwt' } });
  assert.strictEqual(res.status, 401);
});

test('token signed with another secret is rejected', async () => {
  const token = sign({}, 'some-other-secret-some-other-secret-123');
  const res = await fetch(`${base}/api/accounts`, { headers: { Authorization: `Bearer ${token}` } });
  assert.strictEqual(res.status, 401);
});

test('expired token is rejected', async () => {
  const token = sign({ expiresIn: -10 });
  const res = await fetch(`${base}/api/accounts`, { headers: { Authorization: `Bearer ${token}` } });
  assert.strictEqual(res.status, 401);
});

test('token with a different algorithm is rejected', async () => {
  const token = sign({ algorithm: 'HS512' });
  const res = await fetch(`${base}/api/accounts`, { headers: { Authorization: `Bearer ${token}` } });
  assert.strictEqual(res.status, 401);
});

test('valid token passes authentication', async () => {
  const res = await fetch(`${base}/api/accounts`, { headers: { Authorization: `Bearer ${sign()}` } });
  // The account service is not running in this test, so the proxy answers with a gateway error.
  assert.notStrictEqual(res.status, 401);
});

test('auth routes do not require a token', async () => {
  const res = await fetch(`${base}/api/auth/login`, { method: 'POST' });
  assert.notStrictEqual(res.status, 401);
});
