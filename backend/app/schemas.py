"""Dữ liệu vào/ra của API (Pydantic)."""
from datetime import date, datetime
from typing import Annotated, Literal
from zoneinfo import ZoneInfo, ZoneInfoNotFoundError

from pydantic import BaseModel, ConfigDict, EmailStr, Field, StringConstraints, field_validator

Rating = Literal["again", "hard", "good", "easy"]

# Chuỗi tự cắt khoảng trắng hai đầu
Str = Annotated[str, StringConstraints(strip_whitespace=True)]


def _empty_to_none(v: str | None) -> str | None:
    if v is None:
        return None
    v = v.strip()
    return v or None


def _check_timezone(v: str | None) -> str | None:
    if v is None:
        return None
    try:
        ZoneInfo(v)
    except (ZoneInfoNotFoundError, ValueError):
        raise ValueError("Múi giờ không hợp lệ, ví dụ đúng: Asia/Ho_Chi_Minh") from None
    return v


# ---------- Auth / người dùng ----------

class RegisterIn(BaseModel):
    email: EmailStr
    password: str = Field(min_length=6, max_length=128)
    display_name: Annotated[Str, StringConstraints(min_length=1, max_length=100)]
    timezone: str | None = None

    _tz = field_validator("timezone")(_check_timezone)


class LoginIn(BaseModel):
    email: EmailStr
    password: str


class UserOut(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    email: str
    display_name: str
    timezone: str


class TokenOut(BaseModel):
    access_token: str
    token_type: str = "bearer"
    user: UserOut


class UserUpdate(BaseModel):
    display_name: Annotated[Str, StringConstraints(min_length=1, max_length=100)] | None = None
    timezone: str | None = None

    _tz = field_validator("timezone")(_check_timezone)


class ChangePasswordIn(BaseModel):
    old_password: str
    new_password: str = Field(min_length=6, max_length=128)


class ForgotPasswordIn(BaseModel):
    email: EmailStr


class ResetPasswordIn(BaseModel):
    email: EmailStr
    code: Annotated[Str, StringConstraints(pattern=r"^\d{6}$")]
    new_password: str = Field(min_length=6, max_length=128)


# ---------- Bộ thẻ ----------

class DeckIn(BaseModel):
    title: Annotated[Str, StringConstraints(min_length=1, max_length=150)]
    description: str | None = None
    is_public: bool = False

    _desc = field_validator("description")(_empty_to_none)


class DeckOut(BaseModel):
    id: int
    owner_id: int
    owner_name: str
    title: str
    description: str | None
    is_public: bool
    created_at: datetime
    is_owner: bool
    card_count: int
    due_count: int = Field(description="Số thẻ đã học và đến hạn ôn hôm nay")
    new_count: int = Field(description="Số thẻ chưa học lần nào")


# ---------- Từ vựng ----------

class CardIn(BaseModel):
    word: Annotated[Str, StringConstraints(min_length=1, max_length=100)]
    meaning: Annotated[Str, StringConstraints(min_length=1)]
    phonetic: Annotated[str, StringConstraints(max_length=100)] | None = None
    example: str | None = None

    _opt = field_validator("phonetic", "example")(_empty_to_none)


class CardOut(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    deck_id: int
    word: str
    meaning: str
    phonetic: str | None
    example: str | None


class ImportResult(BaseModel):
    added: int
    skipped: int
    errors: list[str]


# ---------- Học ----------

class StudyCard(CardOut):
    is_new: bool
    repetitions: int
    interval_days: int
    ease_factor: float
    due_date: date | None


class StudyOut(BaseModel):
    deck_id: int
    deck_title: str
    due_count: int
    new_count: int
    cards: list[StudyCard]


class ReviewIn(BaseModel):
    rating: Rating


class ReviewOut(BaseModel):
    card_id: int
    rating: Rating
    repetitions: int
    interval_days: int
    ease_factor: float
    due_date: date
    current_streak: int
    longest_streak: int


# ---------- Thống kê ----------

class DailyCount(BaseModel):
    date: date
    count: int


class StatsOut(BaseModel):
    today: date
    current_streak: int
    longest_streak: int
    last_study_date: date | None
    reviews_today: int
    total_reviews: int
    retention_rate: float | None = Field(
        description="Tỷ lệ nhớ trong 30 ngày: số lần không chọn 'again' / tổng số lần ôn. null nếu chưa ôn."
    )
    cards_learned: int
    cards_due_today: int
    deck_count: int
    last_7_days: list[DailyCount]
