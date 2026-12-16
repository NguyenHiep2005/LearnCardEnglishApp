from typing import Literal

from fastapi import APIRouter, Query, Response, status
from sqlalchemy import func, or_, select
from sqlalchemy.orm import Session, joinedload

from app.auth import CurrentUser, DbSession
from app.models import Card, CardProgress, Deck, User
from app.permissions import get_owned_deck, get_viewable_deck, viewable_clause
from app.scheduler import today_in
from app.schemas import DeckIn, DeckOut

router = APIRouter(prefix="/decks", tags=["decks"])


def escape_like(text: str) -> str:
    return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")


def build_deck_outs(db: Session, user: User, decks: list[Deck]) -> list[DeckOut]:
    """Gắn số thẻ, số thẻ đến hạn và số thẻ mới (theo người dùng hiện tại) cho từng bộ."""
    if not decks:
        return []
    ids = [d.id for d in decks]
    today = today_in(user.timezone)

    card_counts = dict(
        db.execute(
            select(Card.deck_id, func.count(Card.id))
            .where(Card.deck_id.in_(ids))
            .group_by(Card.deck_id)
        ).all()
    )
    progress_rows = db.execute(
        select(
            Card.deck_id,
            func.count(CardProgress.card_id),
            func.count(CardProgress.card_id).filter(CardProgress.due_date <= today),
        )
        .join(CardProgress, (CardProgress.card_id == Card.id) & (CardProgress.user_id == user.id))
        .where(Card.deck_id.in_(ids))
        .group_by(Card.deck_id)
    ).all()
    learned = {deck_id: n for deck_id, n, _ in progress_rows}
    due = {deck_id: n for deck_id, _, n in progress_rows}

    return [
        DeckOut(
            id=d.id,
            owner_id=d.owner_id,
            owner_name=d.owner.display_name,
            title=d.title,
            description=d.description,
            is_public=d.is_public,
            created_at=d.created_at,
            is_owner=d.owner_id == user.id,
            card_count=card_counts.get(d.id, 0),
            due_count=due.get(d.id, 0),
            new_count=card_counts.get(d.id, 0) - learned.get(d.id, 0),
        )
        for d in decks
    ]


@router.get("", response_model=list[DeckOut])
def list_decks(
    user: CurrentUser,
    db: DbSession,
    q: str | None = Query(None, description="Tìm theo tên hoặc mô tả bộ thẻ"),
    scope: Literal["all", "mine", "public"] = Query(
        "all", description="all: của mình + công khai; mine: của mình; public: công khai của người khác"
    ),
    limit: int = Query(50, ge=1, le=100),
    offset: int = Query(0, ge=0),
):
    stmt = select(Deck).options(joinedload(Deck.owner))
    if scope == "mine":
        stmt = stmt.where(Deck.owner_id == user.id)
    elif scope == "public":
        stmt = stmt.where(Deck.is_public.is_(True), Deck.owner_id != user.id)
    else:
        stmt = stmt.where(viewable_clause(user))

    if q and q.strip():
        pattern = f"%{escape_like(q.strip())}%"
        stmt = stmt.where(
            or_(Deck.title.ilike(pattern, escape="\\"), Deck.description.ilike(pattern, escape="\\"))
        )

    # Bộ của mình lên trước, sau đó bộ mới nhất
    stmt = (
        stmt.order_by((Deck.owner_id == user.id).desc(), Deck.created_at.desc(), Deck.id.desc())
        .limit(limit)
        .offset(offset)
    )
    decks = list(db.scalars(stmt).unique())
    return build_deck_outs(db, user, decks)


@router.post("", response_model=DeckOut, status_code=status.HTTP_201_CREATED)
def create_deck(body: DeckIn, user: CurrentUser, db: DbSession):
    deck = Deck(owner_id=user.id, **body.model_dump())
    db.add(deck)
    db.commit()
    db.refresh(deck)
    return build_deck_outs(db, user, [deck])[0]


@router.get("/{deck_id}", response_model=DeckOut)
def get_deck(deck_id: int, user: CurrentUser, db: DbSession):
    deck = get_viewable_deck(db, deck_id, user)
    return build_deck_outs(db, user, [deck])[0]


@router.put("/{deck_id}", response_model=DeckOut)
def update_deck(deck_id: int, body: DeckIn, user: CurrentUser, db: DbSession):
    deck = get_owned_deck(db, deck_id, user)
    for field, value in body.model_dump().items():
        setattr(deck, field, value)
    db.commit()
    db.refresh(deck)
    return build_deck_outs(db, user, [deck])[0]


@router.delete("/{deck_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_deck(deck_id: int, user: CurrentUser, db: DbSession):
    deck = get_owned_deck(db, deck_id, user)
    db.delete(deck)
    db.commit()
    return Response(status_code=status.HTTP_204_NO_CONTENT)


@router.post("/{deck_id}/copy", response_model=DeckOut, status_code=status.HTTP_201_CREATED)
def copy_deck(deck_id: int, user: CurrentUser, db: DbSession):
    """Sao chép một bộ thẻ (công khai hoặc của mình) thành bộ riêng tư mới của mình."""
    src = get_viewable_deck(db, deck_id, user)
    title = f"{src.title} (bản sao)"[:150]
    new_deck = Deck(owner_id=user.id, title=title, description=src.description, is_public=False)
    new_deck.cards = [
        Card(word=c.word, meaning=c.meaning, phonetic=c.phonetic, example=c.example)
        for c in src.cards
    ]
    db.add(new_deck)
    db.commit()
    db.refresh(new_deck)
    return build_deck_outs(db, user, [new_deck])[0]
