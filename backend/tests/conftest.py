"""Cấu hình kiểm thử.

Mặc định dùng SQLite trong bộ nhớ (không cần Docker). Muốn chạy trên PostgreSQL thật:
    TEST_DATABASE_URL=postgresql+psycopg://postgres:devpass@localhost:5432/learncard_test pytest
(database learncard_test phải tạo trước; mọi bảng trong đó sẽ bị xóa sau mỗi test).
"""
import os
from datetime import date

os.environ.setdefault("SECRET_KEY", "test-secret-key-for-pytest-only-0123456789")

import pytest
from fastapi.testclient import TestClient
from sqlalchemy import create_engine, event
from sqlalchemy.orm import sessionmaker
from sqlalchemy.pool import StaticPool

from app import models  # noqa: F401
from app.database import Base, get_db
from app.main import app
from app.routers import decks as decks_router
from app.routers import stats as stats_router
from app.routers import study as study_router

TEST_DATABASE_URL = os.environ.get("TEST_DATABASE_URL", "sqlite://")

if TEST_DATABASE_URL.startswith("sqlite"):
    engine = create_engine(
        TEST_DATABASE_URL, connect_args={"check_same_thread": False}, poolclass=StaticPool
    )

    @event.listens_for(engine, "connect")
    def _enable_sqlite_fk(dbapi_conn, _):
        dbapi_conn.execute("PRAGMA foreign_keys=ON")  # để ON DELETE CASCADE hoạt động
else:
    engine = create_engine(TEST_DATABASE_URL)

TestingSession = sessionmaker(bind=engine, autoflush=False, expire_on_commit=False)


@pytest.fixture()
def client():
    Base.metadata.drop_all(engine)
    Base.metadata.create_all(engine)

    def override_get_db():
        db = TestingSession()
        try:
            yield db
        finally:
            db.close()

    app.dependency_overrides[get_db] = override_get_db
    with TestClient(app) as c:
        yield c
    app.dependency_overrides.clear()
    Base.metadata.drop_all(engine)


@pytest.fixture()
def session_maker(client):
    """Session tới DB test (bảng đã được fixture client tạo)."""
    return TestingSession


@pytest.fixture()
def register(client):
    """Tạo tài khoản và trả về header Authorization."""

    def _register(email: str = "a@example.com", password: str = "secret123", name: str = "A"):
        r = client.post(
            "/auth/register", json={"email": email, "password": password, "display_name": name}
        )
        assert r.status_code == 201, r.text
        return {"Authorization": f"Bearer {r.json()['access_token']}"}

    return _register


@pytest.fixture()
def set_today(monkeypatch):
    """Giả lập "hôm nay" để kiểm thử lịch ôn và streak."""

    def _set(d: date):
        for module in (study_router, stats_router, decks_router):
            monkeypatch.setattr(module, "today_in", lambda _tz, d=d: d)

    return _set


@pytest.fixture()
def make_deck(client):
    def _make(headers, title="Animals", cards=(("cat", "con mèo"), ("dog", "con chó")), is_public=False):
        r = client.post("/decks", json={"title": title, "is_public": is_public}, headers=headers)
        assert r.status_code == 201, r.text
        deck = r.json()
        for word, meaning in cards:
            rc = client.post(
                f"/decks/{deck['id']}/cards", json={"word": word, "meaning": meaning}, headers=headers
            )
            assert rc.status_code == 201, rc.text
        return deck

    return _make
