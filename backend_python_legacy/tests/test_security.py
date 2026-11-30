import pytest
from fastapi import APIRouter, Depends
from fastapi.testclient import TestClient
from app.main import app
from app.core.config import settings
from app.core.security import verify_session_token

# Create a test protected route
test_router = APIRouter()

@test_router.get("/test/protected")
def protected_route(token: str = Depends(verify_session_token)):
    return {"status": "authenticated", "token_verified": True}

app.include_router(test_router)

@pytest.fixture
def client():
    with TestClient(app) as c:
        yield c

def test_protected_route_without_token(client):
    # If session token is configured, requesting without it should fail
    token = settings.get_or_create_session_token()
    if token:
        response = client.get("/test/protected")
        assert response.status_code == 401
        assert "authorization" in response.json()["detail"].lower()

def test_protected_route_with_valid_token(client):
    token = settings.get_or_create_session_token()
    response = client.get("/test/protected", headers={"X-IMS-Token": token})
    assert response.status_code == 200
    assert response.json()["status"] == "authenticated"

def test_protected_route_with_invalid_token(client):
    response = client.get("/test/protected", headers={"X-IMS-Token": "invalid-dummy-token"})
    assert response.status_code == 401
