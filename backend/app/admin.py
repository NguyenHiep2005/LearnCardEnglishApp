"""Trang quản trị /admin (sqladmin): quản lý người dùng, bộ thẻ, từ vựng.

Chỉ tài khoản có users.is_admin = true mới đăng nhập được. Mật khẩu (password_hash)
không bao giờ hiện ra: không có trong danh sách, trang chi tiết, file xuất hay form sửa.
Đổi mật khẩu cho người dùng bằng ô "Mật khẩu mới" (để trống thì giữ nguyên).
Tạo admin đầu tiên: python -m app.create_admin <email>
"""
from fastapi import FastAPI
from sqladmin import Admin, ModelView
from sqladmin.authentication import AuthenticationBackend
from sqladmin.exceptions import ModelValidationError
from sqlalchemy import select
from sqlalchemy.orm import sessionmaker
from starlette.concurrency import run_in_threadpool
from starlette.requests import Request
from wtforms import PasswordField
from wtforms.validators import DataRequired, Length, Optional

from app.auth import hash_password, verify_password
from app.config import settings
from app.models import Card, Deck, User

SESSION_KEY = "admin_user_id"
MIN_PASSWORD = 6


class AdminAuth(AuthenticationBackend):
    """Đăng nhập /admin bằng email + mật khẩu của tài khoản có is_admin."""

    def __init__(self, secret_key: str, session_maker: sessionmaker) -> None:
        super().__init__(secret_key=secret_key)
        self.session_maker = session_maker

    def _check_login(self, email: str, password: str) -> int | None:
        with self.session_maker() as db:
            user = db.scalar(select(User).where(User.email == email))
            if user is None or not user.is_admin or not verify_password(password, user.password_hash):
                return None
            return user.id

    def _is_still_admin(self, user_id: int) -> bool:
        with self.session_maker() as db:
            user = db.get(User, user_id)
            return user is not None and user.is_admin

    async def login(self, request: Request) -> bool:
        form = await request.form()
        email = str(form.get("username", "")).strip().lower()
        password = str(form.get("password", ""))
        user_id = await run_in_threadpool(self._check_login, email, password)
        if user_id is None:
            return False  # sqladmin hiện "Invalid credentials"
        request.session.clear()
        request.session[SESSION_KEY] = user_id
        return True

    async def logout(self, request: Request) -> bool:
        request.session.clear()
        return True

    async def authenticate(self, request: Request) -> bool:
        # Kiểm tra lại mỗi lần: bị gỡ quyền admin hoặc bị xóa thì mất quyền vào ngay
        user_id = request.session.get(SESSION_KEY)
        if not isinstance(user_id, int):
            return False
        if not await run_in_threadpool(self._is_still_admin, user_id):
            request.session.clear()
            return False
        return True


def _current_admin_id(request: Request) -> int | None:
    return request.session.get(SESSION_KEY)


class UserAdmin(ModelView, model=User):
    name = "Người dùng"
    name_plural = "Người dùng"
    icon = "fa-solid fa-user"

    column_list = [
        User.id, User.email, User.display_name, User.is_admin,
        User.current_streak, User.longest_streak, User.last_study_date,
    ]
    column_details_exclude_list = [User.password_hash]
    column_export_exclude_list = [User.password_hash]
    form_excluded_columns = [User.password_hash, User.decks]
    column_searchable_list = [User.email, User.display_name]
    column_sortable_list = [User.id, User.email, User.is_admin, User.current_streak, User.last_study_date]
    column_default_sort = (User.id, True)
    column_labels = {
        User.email: "Email", User.display_name: "Tên hiển thị", User.is_admin: "Admin",
        User.timezone: "Múi giờ", User.current_streak: "Streak hiện tại",
        User.longest_streak: "Streak dài nhất", User.last_study_date: "Ngày học cuối",
        User.decks: "Bộ thẻ",
    }

    async def scaffold_form(self, rules=None):
        form_class = await super().scaffold_form(rules)
        form_class.new_password = PasswordField(
            "Mật khẩu mới",
            validators=[Optional(), Length(min=MIN_PASSWORD, max=128)],
            description="Bắt buộc khi tạo người dùng. Khi sửa: để trống thì giữ mật khẩu cũ.",
        )
        return form_class

    async def on_model_change(self, data: dict, model: User, is_created: bool, request: Request) -> None:
        # new_password không phải cột của bảng: lấy ra trước khi sqladmin gán dữ liệu vào model
        new_password = data.pop("new_password", None)
        if data.get("email"):
            data["email"] = data["email"].strip().lower()

        if is_created and not new_password:
            raise ModelValidationError(new_password="Cần đặt mật khẩu cho người dùng mới")
        if new_password:
            model.password_hash = hash_password(new_password)

        if not is_created and model.id == _current_admin_id(request) and not data.get("is_admin"):
            raise ModelValidationError(is_admin="Không thể tự gỡ quyền admin của chính mình")

    async def on_model_delete(self, model: User, request: Request) -> None:
        if model.id == _current_admin_id(request):
            raise ValueError("Không thể tự xóa tài khoản admin đang đăng nhập")


class DeckAdmin(ModelView, model=Deck):
    name = "Bộ thẻ"
    name_plural = "Bộ thẻ"
    icon = "fa-solid fa-layer-group"

    column_list = [Deck.id, Deck.title, Deck.owner, Deck.is_public, Deck.created_at]
    # Không chọn chủ sở hữu trên form: bộ tạo từ trang admin thuộc về admin đang đăng nhập,
    # sửa bộ thẻ thì giữ nguyên chủ cũ.
    form_excluded_columns = [Deck.owner, Deck.cards, Deck.created_at]
    column_searchable_list = [Deck.title]
    column_sortable_list = [Deck.id, Deck.title, Deck.is_public, Deck.created_at]
    column_default_sort = (Deck.id, True)
    column_formatters = {Deck.owner: lambda m, _a: m.owner.email if m.owner else ""}
    column_formatters_detail = {Deck.owner: lambda m, _a: m.owner.email if m.owner else ""}
    column_labels = {
        Deck.title: "Tên bộ", Deck.description: "Mô tả", Deck.is_public: "Công khai",
        Deck.owner: "Chủ sở hữu", Deck.created_at: "Ngày tạo", Deck.cards: "Từ vựng",
    }

    async def on_model_change(self, data: dict, model: Deck, is_created: bool, request: Request) -> None:
        if is_created:
            model.owner_id = _current_admin_id(request)


class CardAdmin(ModelView, model=Card):
    name = "Từ vựng"
    name_plural = "Từ vựng"
    icon = "fa-solid fa-note-sticky"

    column_list = [Card.id, Card.word, Card.meaning, Card.phonetic, Card.deck]
    # Ô "Bộ thẻ" là danh sách thả xuống, mỗi dòng hiện "#id Tên bộ" (Deck.__str__)
    form_args = {"deck": {"validators": [DataRequired()]}}
    form_columns = [Card.deck, Card.word, Card.meaning, Card.phonetic, Card.example]
    column_searchable_list = [Card.word, Card.meaning]
    column_sortable_list = [Card.id, Card.word]
    column_default_sort = (Card.id, True)
    column_labels = {
        Card.word: "Từ", Card.meaning: "Nghĩa", Card.phonetic: "Phiên âm",
        Card.example: "Ví dụ", Card.deck: "Bộ thẻ",
    }


def setup_admin(app: FastAPI, session_maker: sessionmaker) -> Admin:
    admin = Admin(
        app,
        session_maker=session_maker,
        title="LearnCard Admin",
        authentication_backend=AdminAuth(settings.SECRET_KEY, session_maker),
    )
    for view in (UserAdmin, DeckAdmin, CardAdmin):
        admin.add_view(view)
    return admin
