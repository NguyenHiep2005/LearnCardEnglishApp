def test_deck_crud(client, register):
    h = register()
    r = client.post("/decks", json={"title": "  IELTS  ", "description": "", "is_public": False}, headers=h)
    assert r.status_code == 201
    deck = r.json()
    assert deck["title"] == "IELTS" and deck["description"] is None
    assert deck["is_owner"] and deck["card_count"] == 0

    r = client.put(f"/decks/{deck['id']}", json={"title": "IELTS 7.0", "is_public": True}, headers=h)
    assert r.status_code == 200 and r.json()["is_public"] is True

    assert client.get(f"/decks/{deck['id']}", headers=h).json()["title"] == "IELTS 7.0"
    assert client.delete(f"/decks/{deck['id']}", headers=h).status_code == 204
    assert client.get(f"/decks/{deck['id']}", headers=h).status_code == 404


def test_card_crud_and_counts(client, register, make_deck):
    h = register()
    deck = make_deck(h)
    cards = client.get(f"/decks/{deck['id']}/cards", headers=h).json()
    assert [c["word"] for c in cards] == ["cat", "dog"]
    assert client.get(f"/decks/{deck['id']}", headers=h).json()["card_count"] == 2

    cid = cards[0]["id"]
    r = client.put(
        f"/cards/{cid}",
        json={"word": "cat", "meaning": "con mèo", "phonetic": "/kæt/", "example": "The cat sleeps."},
        headers=h,
    )
    assert r.status_code == 200 and r.json()["phonetic"] == "/kæt/"
    assert client.get(f"/cards/{cid}", headers=h).json()["example"] == "The cat sleeps."

    assert client.delete(f"/cards/{cid}", headers=h).status_code == 204
    assert client.get(f"/cards/{cid}", headers=h).status_code == 404
    assert client.post(f"/decks/{deck['id']}/cards", json={"word": "", "meaning": "x"}, headers=h).status_code == 422


def test_deleting_deck_removes_its_cards(client, register, make_deck):
    h = register()
    deck = make_deck(h)
    cid = client.get(f"/decks/{deck['id']}/cards", headers=h).json()[0]["id"]
    client.post(f"/cards/{cid}/review", json={"rating": "good"}, headers=h)
    assert client.delete(f"/decks/{deck['id']}", headers=h).status_code == 204
    assert client.get(f"/cards/{cid}", headers=h).status_code == 404
    assert client.get("/stats", headers=h).json()["cards_learned"] == 0


def test_user_cannot_see_or_edit_private_deck_of_another(client, register, make_deck):
    a = register("a@example.com")
    b = register("b@example.com")
    deck = make_deck(a, title="Secret", is_public=False)
    did = deck["id"]
    cid = client.get(f"/decks/{did}/cards", headers=a).json()[0]["id"]

    assert client.get(f"/decks/{did}", headers=b).status_code == 404
    assert client.put(f"/decks/{did}", json={"title": "hacked"}, headers=b).status_code == 404
    assert client.delete(f"/decks/{did}", headers=b).status_code == 404
    assert client.get(f"/decks/{did}/cards", headers=b).status_code == 404
    assert client.post(f"/decks/{did}/cards", json={"word": "x", "meaning": "y"}, headers=b).status_code == 404
    assert client.get(f"/decks/{did}/study", headers=b).status_code == 404
    assert client.get(f"/cards/{cid}", headers=b).status_code == 404
    assert client.put(f"/cards/{cid}", json={"word": "x", "meaning": "y"}, headers=b).status_code == 404
    assert client.delete(f"/cards/{cid}", headers=b).status_code == 404
    assert client.post(f"/cards/{cid}/review", json={"rating": "good"}, headers=b).status_code == 404
    assert client.post(f"/decks/{did}/copy", headers=b).status_code == 404
    assert all(d["id"] != did for d in client.get("/decks", headers=b).json())
    # Bộ vẫn nguyên vẹn
    assert client.get(f"/decks/{did}", headers=a).json()["title"] == "Secret"


def test_public_deck_view_and_study_but_not_edit(client, register, make_deck):
    a = register("a@example.com", name="Alice")
    b = register("b@example.com")
    deck = make_deck(a, title="Shared", is_public=True)
    did = deck["id"]
    cid = client.get(f"/decks/{did}/cards", headers=a).json()[0]["id"]

    got = client.get(f"/decks/{did}", headers=b).json()
    assert got["is_owner"] is False and got["owner_name"] == "Alice"
    assert client.get(f"/decks/{did}/cards", headers=b).status_code == 200
    assert client.get(f"/decks/{did}/study", headers=b).status_code == 200
    assert client.post(f"/cards/{cid}/review", json={"rating": "good"}, headers=b).status_code == 200

    assert client.put(f"/decks/{did}", json={"title": "x"}, headers=b).status_code == 403
    assert client.delete(f"/decks/{did}", headers=b).status_code == 403
    assert client.post(f"/decks/{did}/cards", json={"word": "x", "meaning": "y"}, headers=b).status_code == 403
    assert client.put(f"/cards/{cid}", json={"word": "x", "meaning": "y"}, headers=b).status_code == 403
    assert client.delete(f"/cards/{cid}", headers=b).status_code == 403


def test_copy_public_deck(client, register, make_deck):
    a = register("a@example.com")
    b = register("b@example.com")
    deck = make_deck(a, title="Shared", is_public=True)
    r = client.post(f"/decks/{deck['id']}/copy", headers=b)
    assert r.status_code == 201
    copy = r.json()
    assert copy["is_owner"] and not copy["is_public"]
    assert copy["title"] == "Shared (bản sao)" and copy["card_count"] == 2
    # B sửa được bản sao, bản gốc không đổi
    assert client.put(f"/decks/{copy['id']}", json={"title": "Mine"}, headers=b).status_code == 200
    assert client.get(f"/decks/{deck['id']}", headers=a).json()["title"] == "Shared"


def test_search_and_scope(client, register, make_deck):
    a = register("a@example.com")
    b = register("b@example.com")
    make_deck(a, title="Animals A", cards=())
    make_deck(a, title="Food 100%", cards=())
    make_deck(b, title="Animals B public", cards=(), is_public=True)
    make_deck(b, title="Animals B private", cards=())

    titles = lambda **params: sorted(d["title"] for d in client.get("/decks", params=params, headers=a).json())  # noqa: E731
    assert titles() == ["Animals A", "Animals B public", "Food 100%"]
    assert titles(q="animal") == ["Animals A", "Animals B public"]
    assert titles(q="ANIMALS", scope="mine") == ["Animals A"]
    assert titles(scope="public") == ["Animals B public"]
    assert titles(q="100%") == ["Food 100%"]
    assert titles(q="%") == ["Food 100%"]  # % được hiểu là ký tự thường, không phải wildcard
    assert titles(q="xyz") == []
    # Bộ của mình đứng trước
    assert client.get("/decks", headers=a).json()[-1]["title"] == "Animals B public"


def test_card_search_in_deck(client, register, make_deck):
    h = register()
    deck = make_deck(h, cards=(("cat", "con mèo"), ("dog", "con chó"), ("bird", "con chim")))
    r = client.get(f"/decks/{deck['id']}/cards", params={"q": "chó"}, headers=h)
    assert [c["word"] for c in r.json()] == ["dog"]


def test_csv_import(client, register, make_deck):
    h = register()
    deck = make_deck(h, cards=(("cat", "con mèo"),))
    csv_text = (
        "word,meaning,phonetic,example\n"
        "apple,quả táo,/ˈæp.əl/,I eat an apple.\n"
        "Cat,con mèo (trùng)\n"
        "banana,quả chuối\n"
        "broken\n"
        "\n"
        '"ice cream","kem, món tráng miệng",,\n'
    )
    r = client.post(
        f"/decks/{deck['id']}/cards/import",
        files={"file": ("words.csv", csv_text.encode("utf-8-sig"), "text/csv")},
        headers=h,
    )
    assert r.status_code == 200, r.text
    body = r.json()
    assert body["added"] == 3 and body["skipped"] == 1
    assert len(body["errors"]) == 1 and body["errors"][0].startswith("Dòng 5")
    cards = {c["word"]: c for c in client.get(f"/decks/{deck['id']}/cards", headers=h).json()}
    assert cards["apple"]["phonetic"] == "/ˈæp.əl/"
    assert cards["ice cream"]["meaning"] == "kem, món tráng miệng"
    assert cards["ice cream"]["phonetic"] is None


def test_csv_import_rejects_non_utf8(client, register, make_deck):
    h = register()
    deck = make_deck(h, cards=())
    r = client.post(
        f"/decks/{deck['id']}/cards/import",
        files={"file": ("w.csv", "táo,apple".encode("cp1258"), "text/csv")},
        headers=h,
    )
    assert r.status_code == 400
