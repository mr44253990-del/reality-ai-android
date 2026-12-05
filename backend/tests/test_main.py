"""Backend tests. No real provider key and no network: /chat and the
cloud agents must fail honestly, and the reconstruction queue must behave
as a queue (QUEUED, then 501 on start — no fake mesh).
"""

import os

os.environ.pop("OPENAI_API_KEY", None)

from fastapi.testclient import TestClient  # noqa: E402

from app.main import app  # noqa: E402

client = TestClient(app)


def test_health_ok_and_reports_no_provider():
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json()["status"] == "ok"
    assert response.json()["provider_configured"] is False


def test_chat_without_key_is_503_not_a_fake_answer():
    response = client.post(
        "/chat",
        json={"messages": [{"role": "user", "content": "Hello"}]},
    )
    assert response.status_code == 503


def test_agents_run_without_provider_marks_cloud_agents_unavailable():
    response = client.post("/agents/run", json={"task": "Research black holes"})
    assert response.status_code == 200
    results = response.json()["results"]
    assert len(results) == 1
    assert results[0]["agent"] == "research"
    assert results[0]["status"] == "not_available_on_backend"


def test_agents_reasoning_works_without_a_provider():
    response = client.post("/agents/run", json={"task": "Plan my day"})
    assert response.status_code == 200
    results = response.json()["results"]
    assert results[0]["agent"] == "reasoning"
    assert results[0]["status"] == "succeeded"


def test_agents_on_device_agent_is_honest_about_backend():
    response = client.post("/agents/run", json={"task": "Measure the room"})
    assert response.status_code == 200
    results = response.json()["results"]
    assert results[0]["agent"] == "spatial"
    assert results[0]["status"] == "not_available_on_backend"


def test_reconstruction_job_queue_and_honest_501():
    created = client.post("/reconstruction/jobs", json={"name": "Desk scan", "image_count": 12})
    assert created.status_code == 201
    job = created.json()
    assert job["status"] == "QUEUED"
    fetched = client.get(f"/reconstruction/jobs/{job['job_id']}")
    assert fetched.status_code == 200
    assert fetched.json()["job_id"] == job["job_id"]
    started = client.post(f"/reconstruction/jobs/{job['job_id']}/start")
    assert started.status_code == 501
    assert "not implemented" in started.json()["detail"].lower()


def test_reconstruction_unknown_job_is_404():
    assert client.get("/reconstruction/jobs/nope").status_code == 404


def test_websocket_reports_no_provider_instead_of_streaming():
    with client.websocket_connect("/ws") as websocket:
        websocket.send_json({"messages": [{"role": "user", "content": "Hi"}]})
        message = websocket.receive_json()
        assert message["type"] == "error"
        assert "OPENAI_API_KEY" in message["message"]
