"""Tạo dữ liệu mẫu để thử app: python -m app.seed

Tài khoản: demo@learncard.app / demo123 (chạy lại nhiều lần không bị nhân đôi).
"""
from sqlalchemy import select

from app.auth import hash_password
from app.database import SessionLocal
from app.models import Card, Deck, User

DEMO_EMAIL = "demo@learncard.app"
DEMO_PASSWORD = "demo123"

DECKS = [
    (
        "Animals - Động vật",
        "Từ vựng cơ bản về động vật",
        True,
        [
            ("cat", "con mèo", "/kæt/", "The cat is sleeping on the sofa."),
            ("dog", "con chó", "/dɒɡ/", "My dog loves to run in the park."),
            ("elephant", "con voi", "/ˈel.ɪ.fənt/", "Elephants have very good memories."),
            ("rabbit", "con thỏ", "/ˈræb.ɪt/", "The rabbit ate a carrot."),
            ("tiger", "con hổ", "/ˈtaɪ.ɡər/", "Tigers are the largest wild cats."),
            ("bird", "con chim", "/bɜːd/", "A bird is singing outside my window."),
        ],
    ),
    (
        "IELTS Academic",
        "Từ học thuật thường gặp trong IELTS",
        False,
        [
            ("analyse", "phân tích", "/ˈæn.əl.aɪz/", "We need to analyse the data carefully."),
            ("significant", "đáng kể, quan trọng", "/sɪɡˈnɪf.ɪ.kənt/", "There was a significant increase in sales."),
            ("approach", "cách tiếp cận", "/əˈprəʊtʃ/", "We need a new approach to the problem."),
            ("evidence", "bằng chứng", "/ˈev.ɪ.dəns/", "There is no evidence to support this claim."),
            ("sustainable", "bền vững", "/səˈsteɪ.nə.bəl/", "We must find sustainable energy sources."),
        ],
    ),
]


def main() -> None:
    with SessionLocal() as db:
        user = db.scalar(select(User).where(User.email == DEMO_EMAIL))
        if user is None:
            user = User(email=DEMO_EMAIL, password_hash=hash_password(DEMO_PASSWORD), display_name="Demo")
            db.add(user)
            db.flush()

        for title, description, is_public, words in DECKS:
            exists = db.scalar(select(Deck.id).where(Deck.owner_id == user.id, Deck.title == title))
            if exists:
                continue
            deck = Deck(owner_id=user.id, title=title, description=description, is_public=is_public)
            deck.cards = [Card(word=w, meaning=m, phonetic=p, example=e) for w, m, p, e in words]
            db.add(deck)
        db.commit()
    print(f"Đã tạo dữ liệu mẫu. Đăng nhập: {DEMO_EMAIL} / {DEMO_PASSWORD}")


if __name__ == "__main__":
    main()
