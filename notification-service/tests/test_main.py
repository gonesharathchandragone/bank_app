import fakeredis
import pytest
import redis
from fastapi.testclient import TestClient

import main


@pytest.fixture(autouse=True)
def fake_redis(monkeypatch):
    fake = fakeredis.FakeRedis(decode_responses=True)
    monkeypatch.setattr(main, "_client", fake)
    return fake


@pytest.fixture
def client():
    return TestClient(main.app)


def test_health_is_up(client):
    res = client.get("/health")
    assert res.status_code == 200
    assert res.json() == {"status": "UP"}


def test_ready_when_redis_reachable(client):
    assert client.get("/ready").status_code == 200


def test_ready_fails_when_redis_down(client, monkeypatch):
    class Broken:
        def ping(self):
            raise redis.ConnectionError("down")

    monkeypatch.setattr(main, "_client", Broken())
    assert client.get("/ready").status_code == 503


def test_notify_stores_and_returns_item(client):
    res = client.post("/notify", json={"userId": 1, "message": "hello"})
    assert res.status_code == 201
    body = res.json()
    assert body["id"] == 1
    assert body["userId"] == 1
    assert body["message"] == "hello"


def test_ids_increase(client):
    first = client.post("/notify", json={"userId": 1, "message": "a"}).json()
    second = client.post("/notify", json={"userId": 1, "message": "b"}).json()
    assert second["id"] == first["id"] + 1


def test_list_returns_only_own_newest_first(client):
    client.post("/notify", json={"userId": 1, "message": "first"})
    client.post("/notify", json={"userId": 2, "message": "other user"})
    client.post("/notify", json={"userId": 1, "message": "second"})

    res = client.get("/notifications", headers={"X-User-Id": "1"})

    assert res.status_code == 200
    assert [n["message"] for n in res.json()] == ["second", "first"]


def test_list_is_capped(client):
    for i in range(main.MAX_PER_USER + 5):
        client.post("/notify", json={"userId": 1, "message": f"m{i}"})
    res = client.get("/notifications", headers={"X-User-Id": "1"})
    assert len(res.json()) == main.MAX_PER_USER
    assert res.json()[0]["message"] == f"m{main.MAX_PER_USER + 4}"


def test_empty_message_is_rejected(client):
    assert client.post("/notify", json={"userId": 1, "message": ""}).status_code == 422


def test_list_requires_user_header(client):
    assert client.get("/notifications").status_code == 422


def test_store_failure_returns_503(client, monkeypatch):
    class Broken:
        def incr(self, *_):
            raise redis.ConnectionError("down")

        def lrange(self, *_):
            raise redis.ConnectionError("down")

    monkeypatch.setattr(main, "_client", Broken())
    assert client.post("/notify", json={"userId": 1, "message": "x"}).status_code == 503
    assert client.get("/notifications", headers={"X-User-Id": "1"}).status_code == 503


def test_metrics_endpoint_is_exposed(client):
    client.get("/health")
    res = client.get("/metrics")
    assert res.status_code == 200
    assert "http_request" in res.text
