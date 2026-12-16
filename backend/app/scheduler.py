"""Thuật toán ôn tập (SM-2 đơn giản hóa) và tính streak. Đặt ở đây để dễ kiểm thử riêng."""
from datetime import date, datetime, timedelta
from zoneinfo import ZoneInfo, ZoneInfoNotFoundError

from app.config import settings

EASE_DELTA = {"again": -0.2, "hard": -0.15, "good": 0.0, "easy": 0.15}
MIN_EASE = 1.3


def schedule(repetitions: int, interval_days: int, ease: float, rating: str) -> tuple[int, int, float]:
    """Trả về (repetitions, interval_days, ease) mới."""
    ease = max(MIN_EASE, ease + EASE_DELTA[rating])

    if rating == "again":
        return 0, 0, ease

    if rating == "hard":
        interval = max(1, round(interval_days * 1.2))
    elif rating == "good":
        interval = {0: 1, 1: 3}.get(repetitions, max(1, round(interval_days * ease)))
    else:  # easy
        interval = {0: 4, 1: 7}.get(repetitions, max(1, round(interval_days * ease * 1.3)))

    return repetitions + 1, interval, ease


def today_in(timezone: str | None) -> date:
    """"Hôm nay" theo múi giờ của người dùng."""
    try:
        tz = ZoneInfo(timezone or settings.DEFAULT_TIMEZONE)
    except (ZoneInfoNotFoundError, ValueError):
        tz = ZoneInfo(settings.DEFAULT_TIMEZONE)
    return datetime.now(tz).date()


def updated_streak(
    current: int, longest: int, last_study_date: date | None, today: date
) -> tuple[int, int, date]:
    """Cập nhật streak khi người dùng học. Trả về (current, longest, last_study_date)."""
    if last_study_date == today:
        return current, longest, today  # đã học hôm nay rồi
    if last_study_date == today - timedelta(days=1):
        current += 1
    else:
        current = 1
    return current, max(longest, current), today


def displayed_streak(current: int, last_study_date: date | None, today: date) -> int:
    """Streak để hiển thị: bằng 0 nếu ngày học cuối cũ hơn hôm qua."""
    if last_study_date is None or last_study_date < today - timedelta(days=1):
        return 0
    return current
