"""Trang quản trị /admin: chỉ admin vào được, không lộ password_hash."""
import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient
from sqlalchemy import select

from app.admin import setup_admin
from app.auth import hash_password, verify_password
from app.models import Card, Deck, User


TestingSession = None  # gán trong fixture admin_client


def add_user(email: str, password: str = "secret123", is_admin: bool = False) -> int:
    with TestingSession() as db:
        user = User(email=email, display_name=email.split("@")[0],
                    password_hash=hash_password(password), is_admin=is_admin)
        db.add(user)
        db.commit()
        return user.id


def get_user(email: str) -> User | None:
    with TestingSession() as db:
        return db.scalar(select(User).where(User.email == email))


@pytest.fixture()
def admin_client(session_maker):
    global TestingSession
    TestingSession = session_maker
    app = FastAPI()
    setup_admin(app, TestingSession)
    with TestClient(app) as c:
        yield c


def login(c: TestClient, email: str, password: str = "secret123"):
    return c.post("/admin/login", data={"username": email, "password": password}, follow_redirects=False)


def user_form(**overrides) -> dict:
    data = {"email": "new@example.com", "display_name": "New", "timezone": "Asia/Ho_Chi_Minh",
            "current_streak": "0", "longest_streak": "0", "last_study_date": "", "new_password": ""}
    data.update(overrides)
    return data


def test_must_login(admin_client):
    r = admin_client.get("/admin/user/list", follow_redirects=False)
    assert r.status_code in (302, 303)
    assert "/admin/login" in r.headers["location"]


def test_non_admin_cannot_login(admin_client):
    add_user("user@example.com")
    assert login(admin_client, "user@example.com").status_code == 400
    assert admin_client.get("/admin/user/list", follow_redirects=False).status_code in (302, 303)


def test_wrong_password(admin_client):
    add_user("boss@example.com", is_admin=True)
    assert login(admin_client, "boss@example.com", "wrong-pass").status_code == 400


def test_admin_sees_users_without_password_hash(admin_client):
    admin_id = add_user("boss@example.com", is_admin=True)
    add_user("user@example.com")
    assert login(admin_client, "BOSS@example.com").status_code in (302, 303)

    for url in ("/admin/user/list", f"/admin/user/details/{admin_id}", f"/admin/user/edit/{admin_id}"):
        r = admin_client.get(url)
        assert r.status_code == 200, url
        assert "argon2" not in r.text and "password_hash" not in r.text, url
    assert "user@example.com" in admin_client.get("/admin/user/list").text



def test_export_disabled(admin_client):
    add_user("boss@example.com", is_admin=True)
    login(admin_client, "boss@example.com")
    for table in ("user", "deck", "card"):
        assert "/export/" not in admin_client.get(f"/admin/{table}/list").text, table
        for fmt in ("csv", "json"):
            assert admin_client.get(f"/admin/{table}/export/{fmt}").status_code == 403, (table, fmt)


def test_create_user_requires_password_and_hashes_it(admin_client):
    add_user("boss@example.com", is_admin=True)
    login(admin_client, "boss@example.com")

    r = admin_client.post("/admin/user/create", data=user_form(), follow_redirects=False)
    assert r.status_code == 400
    assert get_user("new@example.com") is None

    r = admin_client.post("/admin/user/create", data=user_form(new_password="newpass1"), follow_redirects=False)
    assert r.status_code in (302, 303), r.text
    user = get_user("new@example.com")
    assert verify_password("newpass1", user.password_hash)
    assert user.is_admin is False


def test_edit_keeps_or_changes_password(admin_client):
    add_user("boss@example.com", is_admin=True)
    uid = add_user("user@example.com", password="oldpass1")
    login(admin_client, "boss@example.com")

    r = admin_client.post(f"/admin/user/edit/{uid}",
                          data=user_form(email="user@example.com", display_name="Renamed"),
                          follow_redirects=False)
    assert r.status_code in (302, 303), r.text
    user = get_user("user@example.com")
    assert user.display_name == "Renamed" and verify_password("oldpass1", user.password_hash)

    admin_client.post(f"/admin/user/edit/{uid}",
                      data=user_form(email="user@example.com", new_password="newpass2"),
                      follow_redirects=False)
    assert verify_password("newpass2", get_user("user@example.com").password_hash)


def test_admin_cannot_demote_or_delete_self(admin_client):
    admin_id = add_user("boss@example.com", is_admin=True)
    login(admin_client, "boss@example.com")

    r = admin_client.post(f"/admin/user/edit/{admin_id}",
                          data=user_form(email="boss@example.com"), follow_redirects=False)
    assert r.status_code == 400
    admin_client.delete(f"/admin/user/delete?pks={admin_id}")
    assert get_user("boss@example.com").is_admin is True


def test_revoked_admin_loses_access(admin_client):
    add_user("boss@example.com", is_admin=True)
    login(admin_client, "boss@example.com")
    assert admin_client.get("/admin/user/list").status_code == 200

    with TestingSession() as db:
        db.scalar(select(User).where(User.email == "boss@example.com")).is_admin = False
        db.commit()
    assert admin_client.get("/admin/user/list", follow_redirects=False).status_code in (302, 303)


def test_decks_and_cards_pages(admin_client, register, make_deck):
    headers = register("owner@example.com")
    make_deck(headers, title="Animals")
    add_user("boss@example.com", is_admin=True)
    login(admin_client, "boss@example.com")

    decks = admin_client.get("/admin/deck/list")
    assert decks.status_code == 200 and "Animals" in decks.text and "owner@example.com" in decks.text
    cards = admin_client.get("/admin/card/list")
    assert cards.status_code == 200 and "con mèo" in cards.text


def test_create_deck_belongs_to_admin(admin_client):
    admin_id = add_user("boss@example.com", is_admin=True)
    login(admin_client, "boss@example.com")

    form = admin_client.get("/admin/deck/create").text
    assert 'name="owner"' not in form

    r = admin_client.post("/admin/deck/create", data={"title": "Admin deck", "description": ""},
                          follow_redirects=False)
    assert r.status_code in (302, 303), r.text
    with TestingSession() as db:
        deck = db.scalar(select(Deck).where(Deck.title == "Admin deck"))
        assert deck.owner_id == admin_id and deck.is_public is False


def test_create_card_lists_decks_by_title(admin_client, register, make_deck):
    deck = make_deck(register("owner@example.com"), title="Animals")
    add_user("boss@example.com", is_admin=True)
    login(admin_client, "boss@example.com")

    form = admin_client.get("/admin/card/create").text
    assert f"#{deck['id']} Animals" in form

    r = admin_client.post("/admin/card/create",
                          data={"deck": str(deck["id"]), "word": "bird", "meaning": "con chim"},
                          follow_redirects=False)
    assert r.status_code in (302, 303), r.text
    with TestingSession() as db:
        assert db.scalar(select(Card).where(Card.word == "bird")).deck_id == deck["id"]

    r = admin_client.post("/admin/card/create", data={"word": "fish", "meaning": "con cá"},
                          follow_redirects=False)
    assert r.status_code == 400  # phải chọn bộ thẻ


def test_deck_time_shown_in_vietnam_time(admin_client, session_maker):
    from datetime import datetime, timezone
    admin_id = add_user("boss@example.com", is_admin=True)
    with session_maker() as db:
        deck = Deck(owner_id=admin_id, title="Timed",
                    created_at=datetime(2026, 12, 16, 15, 7, tzinfo=timezone.utc))
        db.add(deck)
        db.commit()
        deck_id = deck.id
    login(admin_client, "boss@example.com")

    for url in ("/admin/deck/list", f"/admin/deck/details/{deck_id}"):
        text = admin_client.get(url).text
        assert "16/12/2026 22:07" in text, url
        assert "15:07" not in text, url


def test_new_button_in_vietnamese(admin_client):
    add_user("boss@example.com", is_admin=True)
    login(admin_client, "boss@example.com")
    for table, name in (("user", "Người dùng"), ("deck", "Bộ thẻ"), ("card", "Từ vựng")):
        list_page = admin_client.get(f"/admin/{table}/list").text
        assert f"Tạo {name}" in list_page and "New " not in list_page, table
        assert f"Tạo {name}" in admin_client.get(f"/admin/{table}/create").text, table
