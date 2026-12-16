from datetime import datetime, timedelta, timezone

import pytest

from app import mailer
from app.models import PasswordReset
from app.database import get_db
from app.main import app


@pytest.fixture()
def outbox(monkeypatch):
    """Chặn gửi email, giữ lại các mã đã gửi theo thứ tự."""
    sent: list[tuple[str, str]] = []
    monkeypatch.setattr(mailer, "send_reset_code", lambda to, code: sent.append((to, code)))
    return sent


def _reset(client, email, code, new_password="newpass123"):
    return client.post(
        "/auth/reset-password", json={"email": email, "code": code, "new_password": new_password}
    )


def test_forgot_and_reset_password(client, register, outbox):
    register("a@example.com", password="oldpass123")
    r = client.post("/auth/forgot-password", json={"email": "A@example.com"})
    assert r.status_code == 204
    assert len(outbox) == 1 and outbox[0][0] == "a@example.com"
    code = outbox[0][1]
    assert len(code) == 6 and code.isdigit()

    r = _reset(client, "a@example.com", code)
    assert r.status_code == 200 and r.json()["access_token"]

    # mật khẩu mới dùng được, mật khẩu cũ thì không, mã không dùng lại được
    assert client.post("/auth/login", json={"email": "a@example.com", "password": "newpass123"}).status_code == 200
    assert client.post("/auth/login", json={"email": "a@example.com", "password": "oldpass123"}).status_code == 401
    assert _reset(client, "a@example.com", code).status_code == 400


def test_unknown_email_looks_the_same(client, outbox):
    r = client.post("/auth/forgot-password", json={"email": "nobody@example.com"})
    assert r.status_code == 204
    assert outbox == []
    assert _reset(client, "nobody@example.com", "123456").status_code == 400


def test_wrong_code_and_attempt_limit(client, register, outbox):
    register("a@example.com")
    client.post("/auth/forgot-password", json={"email": "a@example.com"})
    code = outbox[0][1]
    wrong = "000000" if code != "000000" else "111111"
    for _ in range(5):
        assert _reset(client, "a@example.com", wrong).status_code == 400
    # đã sai quá 5 lần: cả mã đúng cũng bị từ chối
    assert _reset(client, "a@example.com", code).status_code == 400


def test_expired_code(client, register, outbox):
    register("a@example.com")
    client.post("/auth/forgot-password", json={"email": "a@example.com"})
    db_gen = app.dependency_overrides[get_db]()  # cùng database với client
    db = next(db_gen)
    reset = db.query(PasswordReset).one()
    reset.expires_at = datetime.now(timezone.utc) - timedelta(minutes=1)
    db.commit()
    db_gen.close()
    assert _reset(client, "a@example.com", outbox[0][1]).status_code == 400


def test_resend_is_throttled(client, register, outbox):
    register("a@example.com")
    client.post("/auth/forgot-password", json={"email": "a@example.com"})
    client.post("/auth/forgot-password", json={"email": "a@example.com"})
    assert len(outbox) == 1  # yêu cầu thứ hai trong vòng 60 giây bị bỏ qua
    # mã đầu tiên vẫn dùng được
    assert _reset(client, "a@example.com", outbox[0][1]).status_code == 200


def test_reset_validation(client):
    r = client.post(
        "/auth/reset-password", json={"email": "a@example.com", "code": "12ab", "new_password": "123"}
    )
    assert r.status_code == 422
