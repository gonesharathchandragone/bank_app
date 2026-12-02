import json
import os
from datetime import datetime, timezone

import redis
from fastapi import FastAPI, Header, HTTPException
from prometheus_fastapi_instrumentator import Instrumentator
from pydantic import BaseModel, Field

REDIS_URL = os.getenv("REDIS_URL", "redis://localhost:6379/0")
MAX_PER_USER = 50
SEQ_KEY = "notifications:seq"

app = FastAPI(title="notification-service")
Instrumentator().instrument(app).expose(app, include_in_schema=False)

_client = None


def get_redis():
    """Lazily create the Redis client so the app can start before Redis is reachable."""
    global _client
    if _client is None:
        _client = redis.Redis.from_url(REDIS_URL, decode_responses=True)
    return _client


def user_key(user_id: int) -> str:
    return f"notifications:user:{user_id}"


class NotifyRequest(BaseModel):
    userId: int
    message: str = Field(min_length=1, max_length=500)


@app.get("/health")
def health():
    """Liveness: the process is up. Does not depend on Redis."""
    return {"status": "UP"}


@app.get("/ready")
def ready():
    """Readiness: the service can reach Redis."""
    try:
        get_redis().ping()
    except redis.RedisError:
        raise HTTPException(status_code=503, detail="Redis unavailable")
    return {"status": "READY"}


@app.post("/notify", status_code=201)
def notify(req: NotifyRequest):
    item = {
        "userId": req.userId,
        "message": req.message,
        "createdAt": datetime.now(timezone.utc).isoformat(),
    }
    try:
        r = get_redis()
        item["id"] = r.incr(SEQ_KEY)
        key = user_key(req.userId)
        r.lpush(key, json.dumps(item))
        r.ltrim(key, 0, MAX_PER_USER - 1)
    except redis.RedisError:
        raise HTTPException(status_code=503, detail="Notification store unavailable")
    return item


@app.get("/notifications")
def list_notifications(x_user_id: int = Header(alias="X-User-Id")):
    try:
        raw = get_redis().lrange(user_key(x_user_id), 0, MAX_PER_USER - 1)
    except redis.RedisError:
        raise HTTPException(status_code=503, detail="Notification store unavailable")
    return [json.loads(x) for x in raw]
