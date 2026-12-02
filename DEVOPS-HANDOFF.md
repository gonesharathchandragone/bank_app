# DevOps handoff

## Images
`bank/auth-service`, `bank/account-service`, `bank/transaction-service`,
`bank/notification-service`, `bank/api-gateway`, `bank/frontend`, and
`bank/postgres`. Application image build contexts are their service folders;
the PostgreSQL image uses `db/` as its build context. The root `Jenkinsfile`
builds the Java JARs and all seven images using `sh` and `docker build`, tagged
with the Jenkins build number. Redis uses the official `redis:7-alpine` image.

## Build commands per service
| Service                          | Build + test                          | Notes |
|----------------------------------|---------------------------------------|-------|
| auth / account / transaction     | `mvn -B clean verify`                 | Produces `target/*.jar` and `target/site/jacoco/jacoco.xml`. Build the JAR before `docker build`. |
| api-gateway                      | `npm ci && npm test`                  | Needs `package-lock.json` (see below). Coverage: `coverage/lcov.info` |
| frontend                         | `npm ci && npm test`                  | Coverage: `coverage/lcov.info`. The Dockerfile runs the production build. |
| notification-service             | `pip install -r requirements-dev.txt && pytest --cov=main --cov-report=xml` | Coverage: `coverage.xml` |

SonarQube: Java projects carry `sonar.*` properties in `pom.xml` (run `mvn sonar:sonar`);
the other three have a `sonar-project.properties`.

## Ports, probes, metrics
| Service              | Port | Liveness                         | Readiness                         | Metrics                    |
|----------------------|------|----------------------------------|-----------------------------------|----------------------------|
| auth / account / tx  | 8081 / 8082 / 8083 | `/actuator/health/liveness` | `/actuator/health/readiness` | `/actuator/prometheus`     |
| notification-service | 8084 | `/health`                        | `/ready` (checks Redis)           | `/metrics`                 |
| api-gateway          | 8080 | `/health`                        | `/health`                         | `/metrics`                 |
| frontend             | 8080 | `/`                              | `/`                               | -                          |

Route only the frontend and `/api/*` through the Ingress. Keep `/metrics`, `/actuator/*`
and `/internal/*` off the public path. `/internal/accounts/**` is for service-to-service calls only.

## Environment variables
| Variable                    | Used by                     | Notes |
|-----------------------------|-----------------------------|-------|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | auth, account, transaction | One database per service. Flyway runs migrations on startup. |
| `JWT_SECRET`                | auth-service, api-gateway   | Must be identical in both. 32-47 characters (HS256). Put it in a secret store. |
| `JWT_EXPIRY_MINUTES`        | auth-service                | Default 60 |
| `ACCOUNT_SERVICE_URL`       | transaction-service, api-gateway | e.g. `http://account-service:8082` |
| `NOTIFICATION_SERVICE_URL`  | transaction-service, api-gateway | e.g. `http://notification-service:8084` |
| `AUTH_SERVICE_URL`, `TRANSACTION_SERVICE_URL` | api-gateway | |
| `REDIS_URL`                 | notification-service        | e.g. `redis://redis:6379/0` |

## Notes for Kubernetes
- Services shut down gracefully on SIGTERM (20s timeout); set `terminationGracePeriodSeconds` above that.
- All services are stateless and can run multiple replicas. State lives in Postgres and Redis.
- `JAVA_OPTS` defaults to `-XX:MaxRAMPercentage=75`; set memory limits on the pods.
- Flyway runs inside each Java service at startup. With several replicas it takes a lock, so this is safe.

## Open items for DevOps
- Generate and commit `package-lock.json` for `api-gateway` and `frontend` (run `npm install` once).
  The Dockerfiles use `npm ci` when the lock file exists and fall back to `npm install` otherwise.
- Create the three Postgres databases (`authdb`, `accountdb`, `transactiondb`) in the managed database, or use the repository's PostgreSQL image for local/containerized environments.
- Provide Redis (managed, e.g. ElastiCache) and the secrets above.

`docker-compose.yml` and `.env` are for local development only and are not part of the deployment.
