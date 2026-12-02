#!/usr/bin/env bash
# Builds the three Java JARs (the Dockerfiles copy target/*.jar).
# In CI the pipeline does this once; locally run it before `docker compose up --build`.
set -euo pipefail
cd "$(dirname "$0")/.."
for svc in auth-service account-service transaction-service; do
  echo "==> building $svc"
  (cd "$svc" && mvn -B -q clean package)
done
