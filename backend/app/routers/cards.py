import csv
import io

from fastapi import APIRouter, HTTPException, Query, Response, UploadFile, status
from pydantic import ValidationError
from sqlalchemy import func, or_, select

from app.auth import CurrentUser, DbSession
from app.models import Card
from app.routers.decks import escape_like
from app.permissions import get_owned_card, get_owned_deck, get_viewable_card, get_viewable_deck
from app.schemas import CardIn, CardOut, ImportResult

router = APIRouter(tags=["cards"])

MAX_CSV_BYTES = 1024 * 1024  # 1 MB
CSV_COLUMNS = ("word", "meaning", "phonetic", "example")


@router.get("/decks/{deck_id}/cards", response_model=list[CardOut])
def list_cards(
    deck_id: int,
    user: CurrentUser,
    db: DbSession,
    q: str | None = Query(None, description="Lọc theo từ hoặc nghĩa"),
):
    get_viewable_deck(db, deck_id, user)
    stmt = select(Card).where(Card.deck_id == deck_id)
    if q and q.strip():
        pattern = f"%{escape_like(q.strip())}%"
        stmt = stmt.where(or_(Card.word.ilike(pattern, escape="\\"), Card.meaning.ilike(pattern, escape="\\")))
    return db.scalars(stmt.order_by(Card.id)).all()


@router.post(
    "/decks/{deck_id}/cards", response_model=CardOut, status_code=status.HTTP_201_CREATED
)
def create_card(deck_id: int, body: CardIn, user: CurrentUser, db: DbSession):
    get_owned_deck(db, deck_id, user)
    card = Card(deck_id=deck_id, **body.model_dump())
    db.add(card)
    db.commit()
    db.refresh(card)
    return card


@router.post("/decks/{deck_id}/cards/import", response_model=ImportResult)
async def import_cards(deck_id: int, file: UploadFile, user: CurrentUser, db: DbSession):
    """Nhập từ vựng từ file CSV (UTF-8), mỗi dòng: word,meaning[,phonetic][,example].

    Dòng tiêu đề (bắt đầu bằng `word`) được bỏ qua. Từ đã có trong bộ (không phân biệt hoa thường) bị bỏ qua.
    """
    get_owned_deck(db, deck_id, user)

    raw = await file.read(MAX_CSV_BYTES + 1)
    if len(raw) > MAX_CSV_BYTES:
        raise HTTPException(status.HTTP_413_CONTENT_TOO_LARGE, "File CSV vượt quá 1 MB")
    try:
        text = raw.decode("utf-8-sig")
    except UnicodeDecodeError:
        raise HTTPException(status.HTTP_400_BAD_REQUEST, "File CSV phải được lưu bằng UTF-8") from None

    existing = {
        w.lower()
        for w in db.scalars(select(func.lower(Card.word)).where(Card.deck_id == deck_id))
    }
    added, skipped, errors = 0, 0, []

    for line_no, row in enumerate(csv.reader(io.StringIO(text)), start=1):
        if not row or all(not cell.strip() for cell in row):
            continue
        if line_no == 1 and row[0].strip().lower() == "word":
            continue  # dòng tiêu đề

        values = dict(zip(CSV_COLUMNS, (cell.strip() for cell in row)))
        try:
            card_in = CardIn(**values)
        except ValidationError as e:
            fields = ", ".join(str(err["loc"][0]) for err in e.errors())
            errors.append(f"Dòng {line_no}: thiếu hoặc sai {fields}")
            continue

        key = card_in.word.lower()
        if key in existing:
            skipped += 1
            continue
        existing.add(key)
        db.add(Card(deck_id=deck_id, **card_in.model_dump()))
        added += 1

    db.commit()
    return ImportResult(added=added, skipped=skipped, errors=errors)


@router.get("/cards/{card_id}", response_model=CardOut)
def get_card(card_id: int, user: CurrentUser, db: DbSession):
    return get_viewable_card(db, card_id, user)


@router.put("/cards/{card_id}", response_model=CardOut)
def update_card(card_id: int, body: CardIn, user: CurrentUser, db: DbSession):
    card = get_owned_card(db, card_id, user)
    for field, value in body.model_dump().items():
        setattr(card, field, value)
    db.commit()
    db.refresh(card)
    return card


@router.delete("/cards/{card_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_card(card_id: int, user: CurrentUser, db: DbSession):
    card = get_owned_card(db, card_id, user)
    db.delete(card)
    db.commit()
    return Response(status_code=status.HTTP_204_NO_CONTENT)
