# Banking app (microservices)

Six services plus Postgres and Redis. Prepared for a Jenkins CI + GitOps CD + Kubernetes setup.
See `DEVOPS-HANDOFF.md` for what the DevOps side needs.

| Service              | Stack                  | Port | Data                          |
|----------------------|------------------------|------|-------------------------------|
| frontend             | React + Vite + Nginx   | 8080 | -                             |
| api-gateway          | Node.js / Express      | 8080 | -                             |
| auth-service         | Spring Boot 3.5, Java 25 LTS | 8081 | Postgres `authdb`             |
| account-service      | Spring Boot 3.5, Java 25 LTS | 8082 | Postgres `accountdb`          |
| transaction-service  | Spring Boot 3.5, Java 25 LTS | 8083 | Postgres `transactiondb`      |
| notification-service | Python 3.12 / FastAPI  | 8084 | Redis                         |

## What changed from the first version
- Unit tests in every service, with coverage reports for SonarQube
- Flyway migrations replace `ddl-auto: update` (Hibernate now only validates)
- Prometheus metrics on every backend service
- Notification service stores data in Redis, so it can run several replicas
- Java Dockerfiles copy a pre-built JAR (built once by CI)
- Graceful shutdown and liveness/readiness endpoints for Kubernetes

## Run the tests
    cd auth-service && mvn clean verify          # likewise account-service, transaction-service
    cd api-gateway && npm install && npm test
    cd frontend && npm install && npm test
    cd notification-service && pip install -r requirements-dev.txt && pytest --cov=main --cov-report=xml

## Run locally (development only)
    ./scripts/build-jars.sh
    docker compose up --build
UI: http://localhost:3000 - API: http://localhost:8000

## Build images with Jenkins
The root `Jenkinsfile` builds the Java JARs and then builds each application image
with `docker build` via Jenkins `sh` steps. It also builds the PostgreSQL image
from `db/Dockerfile`, which includes `db/init.sql`. Images are tagged
`bank/<image>:<BUILD_NUMBER>`; the pipeline builds them locally on the Jenkins
agent and does not push them to a registry.

Configure a Linux Jenkins agent with Docker, Bash, Maven, and Java 25 available.
Redis uses the official `redis:7-alpine` image and is not built from this repository.

## API (via gateway)
    POST /api/auth/register         {username,password}
    POST /api/auth/login            {username,password} -> {token}
    GET  /api/accounts              (Bearer token)
    POST /api/accounts              {initialDeposit}
    POST /api/accounts/{id}/deposit {amount}
    POST /api/transactions/transfer {fromAccountId,toAccountId,amount}
    GET  /api/transactions
    GET  /api/notifications

## Known limits (demo grade)
- No refresh tokens, rate limiting, or audit log yet
- Money amounts are `NUMERIC(19,2)`; one currency (USD)
- Tests are unit tests with mocks; there are no database integration tests yet
