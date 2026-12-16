from datetime import date, timedelta

D1 = date(2026, 12, 1)


def _review(client, h, card_id, rating):
    r = client.post(f"/cards/{card_id}/review", json={"rating": rating}, headers=h)
    assert r.status_code == 200, r.text
    return r.json()


def test_empty_deck_study(client, register, make_deck):
    h = register()
    deck = make_deck(h, cards=())
    r = client.get(f"/decks/{deck['id']}/study", headers=h)
    assert r.status_code == 200
    assert r.json() == {"deck_id": deck["id"], "deck_title": "Animals", "due_count": 0, "new_count": 0, "cards": []}


def test_study_flow_new_due_and_schedule(client, register, make_deck, set_today):
    h = register()
    deck = make_deck(h, cards=(("cat", "a"), ("dog", "b"), ("cow", "c")))
    did = deck["id"]
    set_today(D1)

    s = client.get(f"/decks/{did}/study", headers=h).json()
    assert (s["due_count"], s["new_count"]) == (0, 3)
    assert all(c["is_new"] for c in s["cards"])
    cat, dog, cow = (c["id"] for c in s["cards"])

    r = _review(client, h, cat, "good")
    assert (r["interval_days"], r["due_date"]) == (1, str(D1 + timedelta(days=1)))
    r = _review(client, h, dog, "again")
    assert (r["interval_days"], r["due_date"]) == (0, str(D1))  # "again" → ôn lại ngay hôm nay
    _review(client, h, cow, "easy")  # 4 ngày

    s = client.get(f"/decks/{did}/study", headers=h).json()
    assert (s["due_count"], s["new_count"]) == (1, 0)
    assert [c["id"] for c in s["cards"]] == [dog]

    deck_info = client.get(f"/decks/{did}", headers=h).json()
    assert (deck_info["due_count"], deck_info["new_count"]) == (1, 0)

    # Ngày hôm sau: dog (quá hạn) và cat (đến hạn)
    set_today(D1 + timedelta(days=1))
    s = client.get(f"/decks/{did}/study", headers=h).json()
    assert sorted(c["id"] for c in s["cards"]) == sorted([cat, dog])
    assert s["cards"][0]["id"] == dog  # quá hạn lâu nhất đứng đầu

    r = _review(client, h, cat, "good")
    assert (r["repetitions"], r["interval_days"]) == (2, 3)


def test_new_limit(client, register, make_deck):
    h = register()
    deck = make_deck(h, cards=[(f"w{i}", "m") for i in range(5)])
    s = client.get(f"/decks/{deck['id']}/study", params={"new_limit": 2}, headers=h).json()
    assert s["new_count"] == 5 and len(s["cards"]) == 2


def test_invalid_rating(client, register, make_deck):
    h = register()
    deck = make_deck(h)
    cid = client.get(f"/decks/{deck['id']}/cards", headers=h).json()[0]["id"]
    assert client.post(f"/cards/{cid}/review", json={"rating": "perfect"}, headers=h).status_code == 422


def test_progress_is_per_user(client, register, make_deck, set_today):
    a = register("a@example.com")
    b = register("b@example.com")
    deck = make_deck(a, is_public=True)
    set_today(D1)
    cid = client.get(f"/decks/{deck['id']}/cards", headers=a).json()[0]["id"]
    _review(client, a, cid, "easy")
    assert client.get(f"/decks/{deck['id']}/study", headers=a).json()["new_count"] == 1
    assert client.get(f"/decks/{deck['id']}/study", headers=b).json()["new_count"] == 2


def test_streak_via_api(client, register, make_deck, set_today):
    h = register()
    deck = make_deck(h)
    cid = client.get(f"/decks/{deck['id']}/cards", headers=h).json()[0]["id"]

    set_today(D1)
    assert _review(client, h, cid, "again")["current_streak"] == 1
    assert _review(client, h, cid, "again")["current_streak"] == 1  # cùng ngày

    set_today(D1 + timedelta(days=1))
    assert _review(client, h, cid, "again")["current_streak"] == 2  # ngày kế tiếp
    set_today(D1 + timedelta(days=2))
    assert client.get("/stats", headers=h).json()["current_streak"] == 2  # chưa học hôm nay vẫn giữ

    set_today(D1 + timedelta(days=3))
    stats = client.get("/stats", headers=h).json()
    assert stats["current_streak"] == 0 and stats["longest_streak"] == 2  # bỏ một ngày
    r = _review(client, h, cid, "again")
    assert (r["current_streak"], r["longest_streak"]) == (1, 2)


def test_stats(client, register, make_deck, set_today):
    h = register()
    deck = make_deck(h, cards=(("cat", "a"), ("dog", "b"), ("cow", "c")))
    cat, dog, cow = (c["id"] for c in client.get(f"/decks/{deck['id']}/cards", headers=h).json())

    empty = client.get("/stats", headers=h).json()
    assert empty["retention_rate"] is None and empty["total_reviews"] == 0 and empty["deck_count"] == 1

    set_today(D1)
    _review(client, h, cat, "good")
    _review(client, h, dog, "again")
    set_today(D1 + timedelta(days=1))
    _review(client, h, dog, "good")
    _review(client, h, cow, "easy")

    s = client.get("/stats", headers=h).json()
    assert s["today"] == str(D1 + timedelta(days=1))
    assert s["reviews_today"] == 2 and s["total_reviews"] == 4
    assert s["retention_rate"] == 0.75
    assert s["cards_learned"] == 3
    assert s["cards_due_today"] == 1  # cat (hạn D1+1)
    assert len(s["last_7_days"]) == 7
    assert [d["count"] for d in s["last_7_days"]][-2:] == [2, 2]
    assert s["current_streak"] == 2


def test_new_user_without_decks(client, register):
    """Tài khoản mới tinh: các màn hình chính đều nhận dữ liệu rỗng hợp lệ, không lỗi."""
    h = register()
    for scope in ("all", "mine", "public"):
        r = client.get(f"/decks?scope={scope}", headers=h)
        assert r.status_code == 200 and r.json() == [], scope
    stats = client.get("/stats", headers=h).json()
    assert stats["deck_count"] == 0 and stats["total_reviews"] == 0 and stats["cards_due_today"] == 0
    assert stats["current_streak"] == 0 and stats["retention_rate"] is None
    assert len(stats["last_7_days"]) == 7 and all(d["count"] == 0 for d in stats["last_7_days"])


def test_empty_deck_cards_and_copy(client, register, make_deck):
    a = register("a@example.com")
    b = register("b@example.com")
    deck = make_deck(a, title="Empty", cards=(), is_public=True)
    assert client.get(f"/decks/{deck['id']}/cards", headers=a).json() == []
    assert client.get(f"/decks/{deck['id']}", headers=a).json()["card_count"] == 0

    copy = client.post(f"/decks/{deck['id']}/copy", headers=b)
    assert copy.status_code == 201 and copy.json()["card_count"] == 0
    assert client.get(f"/decks/{copy.json()['id']}/study", headers=b).json()["cards"] == []
