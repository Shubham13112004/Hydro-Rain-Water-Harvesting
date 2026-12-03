"""Phase 1 smoke tests: the service starts and reports honest status."""
from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)


def test_root():
    response = client.get("/")
    assert response.status_code == 200
    body = response.json()
    assert body["service"] == "hydro-rain-guard-ai"
    assert body["health"] == "/health"


def test_health_reports_honest_llm_status():
    response = client.get("/health")
    assert response.status_code == 200
    body = response.json()
    assert body["status"] == "ok"
    # No key is configured in tests: the service must say so, not pretend.
    assert body["llm_configured"] is False
    assert body["llm_provider"] == "none"


def test_health_has_timing_header():
    response = client.get("/health")
    assert "X-Response-Time-Ms" in response.headers


def test_readiness_with_grid_asset():
    response = client.get("/health/ready")
    assert response.status_code == 200
    # The public-domain CMAP grid ships with the repo.
    assert response.json()["rainfall_grid_available"] is True
