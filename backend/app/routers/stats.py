from datetime import timedelta

from fastapi import APIRouter
from sqlalchemy import func, select

from app.auth import CurrentUser, DbSession
from app.models import Card, CardProgress, Deck, ReviewLog
from app.permissions import viewable_clause
from app.scheduler import displayed_streak, today_in
from app.schemas import DailyCount, StatsOut

router = APIRouter(tags=["stats"])

RETENTION_WINDOW_DAYS = 30


@router.get("/stats", response_model=StatsOut)
def get_stats(user: CurrentUser, db: DbSession):
    today = today_in(user.timezone)
    my_logs = select(func.count()).select_from(ReviewLog).where(ReviewLog.user_id == user.id)

    reviews_today = db.scalar(my_logs.where(ReviewLog.reviewed_on == today))
    total_reviews = db.scalar(my_logs)

    window_start = today - timedelta(days=RETENTION_WINDOW_DAYS - 1)
    window_total, window_remembered = db.execute(
        select(func.count(), func.count().filter(ReviewLog.rating != "again")).where(
            ReviewLog.user_id == user.id, ReviewLog.reviewed_on >= window_start
        )
    ).one()
    retention = round(window_remembered / window_total, 4) if window_total else None

    # Chỉ tính thẻ thuộc bộ người dùng còn được xem (bộ công khai có thể bị chuyển riêng tư)
    my_progress = (
        select(func.count())
        .select_from(CardProgress)
        .join(Card, Card.id == CardProgress.card_id)
        .join(Deck, Deck.id == Card.deck_id)
        .where(CardProgress.user_id == user.id, viewable_clause(user))
    )
    cards_learned = db.scalar(my_progress)
    cards_due_today = db.scalar(my_progress.where(CardProgress.due_date <= today))
    deck_count = db.scalar(select(func.count()).select_from(Deck).where(Deck.owner_id == user.id))

    week_start = today - timedelta(days=6)
    per_day = dict(
        db.execute(
            select(ReviewLog.reviewed_on, func.count())
            .where(ReviewLog.user_id == user.id, ReviewLog.reviewed_on >= week_start)
            .group_by(ReviewLog.reviewed_on)
        ).all()
    )
    last_7_days = [
        DailyCount(date=d, count=per_day.get(d, 0))
        for d in (week_start + timedelta(days=i) for i in range(7))
    ]

    return StatsOut(
        today=today,
        current_streak=displayed_streak(user.current_streak, user.last_study_date, today),
        longest_streak=user.longest_streak,
        last_study_date=user.last_study_date,
        reviews_today=reviews_today,
        total_reviews=total_reviews,
        retention_rate=retention,
        cards_learned=cards_learned,
        cards_due_today=cards_due_today,
        deck_count=deck_count,
        last_7_days=last_7_days,
    )
