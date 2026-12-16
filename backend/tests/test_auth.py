from app.auth import create_access_token


def test_register_and_me(client, register):
    headers = register("Alice@Example.com", name="Alice")
    r = client.get("/auth/me", headers=headers)
    assert r.status_code == 200
    assert r.json()["email"] == "alice@example.com"
    assert r.json()["timezone"] == "Asia/Ho_Chi_Minh"


def test_duplicate_email_case_insensitive(client, register):
    register("a@example.com")
    r = client.post(
        "/auth/register",
        json={"email": "A@EXAMPLE.com", "password": "secret123", "display_name": "B"},
    )
    assert r.status_code == 409


def test_register_validation(client):
    r = client.post("/auth/register", json={"email": "not-an-email", "password": "123", "display_name": ""})
    assert r.status_code == 422
    r = client.post(
        "/auth/register",
        json={"email": "x@example.com", "password": "secret123", "display_name": "X", "timezone": "Mars/Base"},
    )
    assert r.status_code == 422


def test_login_ok_and_wrong_password(client, register):
    register("a@example.com", password="secret123")
    ok = client.post("/auth/login", json={"email": "A@example.com", "password": "secret123"})
    assert ok.status_code == 200 and ok.json()["access_token"]
    bad = client.post("/auth/login", json={"email": "a@example.com", "password": "wrong-pass"})
    assert bad.status_code == 401
    missing = client.post("/auth/login", json={"email": "nobody@example.com", "password": "secret123"})
    assert missing.status_code == 401


def test_missing_invalid_and_expired_token(client, register):
    register()
    assert client.get("/decks").status_code == 401
    assert client.get("/decks", headers={"Authorization": "Bearer garbage"}).status_code == 401
    expired = create_access_token(1, expires_minutes=-1)
    r = client.get("/decks", headers={"Authorization": f"Bearer {expired}"})
    assert r.status_code == 401
    assert "hết hạn" in r.json()["detail"]


def test_update_profile_and_change_password(client, register):
    headers = register(password="secret123")
    r = client.put("/auth/me", json={"display_name": "New Name", "timezone": "Asia/Tokyo"}, headers=headers)
    assert r.status_code == 200 and r.json()["display_name"] == "New Name"

    bad = client.post(
        "/auth/change-password", json={"old_password": "nope", "new_password": "another1"}, headers=headers
    )
    assert bad.status_code == 400
    ok = client.post(
        "/auth/change-password", json={"old_password": "secret123", "new_password": "another1"}, headers=headers
    )
    assert ok.status_code == 204
    assert client.post("/auth/login", json={"email": "a@example.com", "password": "another1"}).status_code == 200
