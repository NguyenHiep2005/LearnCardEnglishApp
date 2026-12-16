from datetime import timedelta

from fastapi import APIRouter, Query
from sqlalchemy import func, select

from app.auth import CurrentUser, DbSession
from app.models import Card, CardProgress, ReviewLog
from app.permissions import get_viewable_card, get_viewable_deck
from app.scheduler import schedule, today_in, updated_streak
from app.schemas import ReviewIn, ReviewOut, StudyCard, StudyOut

router = APIRouter(tags=["study"])


@router.get("/decks/{deck_id}/study", response_model=StudyOut)
def study_session(
    deck_id: int,
    user: CurrentUser,
    db: DbSession,
    new_limit: int = Query(20, ge=0, le=200, description="Số thẻ mới tối đa"),
    review_limit: int = Query(100, ge=0, le=500, description="Số thẻ ôn tối đa"),
):
    """Thẻ đến hạn ôn (cũ nhất trước) rồi tới thẻ mới (chưa học lần nào)."""
    deck = get_viewable_deck(db, deck_id, user)
    today = today_in(user.timezone)

    progress_join = (CardProgress.card_id == Card.id) & (CardProgress.user_id == user.id)
    due_filter = (Card.deck_id == deck_id, CardProgress.due_date <= today)
    new_filter = (Card.deck_id == deck_id, CardProgress.card_id.is_(None))

    due_count = db.scalar(select(func.count()).select_from(Card).join(CardProgress, progress_join).where(*due_filter))
    new_count = db.scalar(select(func.count()).select_from(Card).outerjoin(CardProgress, progress_join).where(*new_filter))

    due_rows = db.execute(
        select(Card, CardProgress)
        .join(CardProgress, progress_join)
        .where(*due_filter)
        .order_by(CardProgress.due_date, Card.id)
        .limit(review_limit)
    ).all()
    new_cards = db.scalars(
        select(Card).outerjoin(CardProgress, progress_join).where(*new_filter).order_by(Card.id).limit(new_limit)
    ).all()

    cards = [
        StudyCard(
            **{f: getattr(card, f) for f in ("id", "deck_id", "word", "meaning", "phonetic", "example")},
            is_new=False,
            repetitions=p.repetitions,
            interval_days=p.interval_days,
            ease_factor=p.ease_factor,
            due_date=p.due_date,
        )
        for card, p in due_rows
    ] + [
        StudyCard(
            **{f: getattr(card, f) for f in ("id", "deck_id", "word", "meaning", "phonetic", "example")},
            is_new=True,
            repetitions=0,
            interval_days=0,
            ease_factor=2.5,
            due_date=None,
        )
        for card in new_cards
    ]
    return StudyOut(
        deck_id=deck.id, deck_title=deck.title, due_count=due_count, new_count=new_count, cards=cards
    )


@router.post("/cards/{card_id}/review", response_model=ReviewOut)
def review_card(card_id: int, body: ReviewIn, user: CurrentUser, db: DbSession):
    """Gửi đánh giá mức nhớ; trả về lịch ôn tiếp theo và streak mới."""
    card = get_viewable_card(db, card_id, user)
    today = today_in(user.timezone)

    progress = db.get(CardProgress, (user.id, card.id))
    if progress is None:
        progress = CardProgress(user_id=user.id, card_id=card.id, repetitions=0, interval_days=0, ease_factor=2.5, due_date=today)
        db.add(progress)

    reps, interval, ease = schedule(progress.repetitions, progress.interval_days, progress.ease_factor, body.rating)
    progress.repetitions = reps
    progress.interval_days = interval
    progress.ease_factor = round(ease, 4)
    progress.due_date = today + timedelta(days=interval)

    db.add(ReviewLog(user_id=user.id, card_id=card.id, rating=body.rating, reviewed_on=today))
    user.current_streak, user.longest_streak, user.last_study_date = updated_streak(
        user.current_streak, user.longest_streak, user.last_study_date, today
    )
    db.commit()

    return ReviewOut(
        card_id=card.id,
        rating=body.rating,
        repetitions=progress.repetitions,
        interval_days=progress.interval_days,
        ease_factor=progress.ease_factor,
        due_date=progress.due_date,
        current_streak=user.current_streak,
        longest_streak=user.longest_streak,
    )
