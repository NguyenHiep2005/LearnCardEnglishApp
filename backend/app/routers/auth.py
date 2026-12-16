import secrets
from datetime import datetime, timedelta, timezone

from fastapi import APIRouter, BackgroundTasks, HTTPException, Response, status
from sqlalchemy import select
from sqlalchemy.exc import IntegrityError

from app.auth import CurrentUser, DbSession, create_access_token, hash_password, verify_password
from app import mailer
from app.config import settings
from app.models import PasswordReset, User
from app.schemas import (
    ChangePasswordIn,
    ForgotPasswordIn,
    LoginIn,
    RegisterIn,
    ResetPasswordIn,
    TokenOut,
    UserOut,
    UserUpdate,
)

router = APIRouter(prefix="/auth", tags=["auth"])

EMAIL_TAKEN = "Email đã được sử dụng"


def _token_for(user: User) -> TokenOut:
    return TokenOut(access_token=create_access_token(user.id), user=UserOut.model_validate(user))


@router.post("/register", response_model=TokenOut, status_code=status.HTTP_201_CREATED)
def register(body: RegisterIn, db: DbSession):
    email = body.email.lower()
    if db.scalar(select(User.id).where(User.email == email)) is not None:
        raise HTTPException(status.HTTP_409_CONFLICT, EMAIL_TAKEN)

    user = User(
        email=email,
        password_hash=hash_password(body.password),
        display_name=body.display_name,
        timezone=body.timezone or settings.DEFAULT_TIMEZONE,
    )
    db.add(user)
    try:
        db.commit()
    except IntegrityError:  # hai yêu cầu đăng ký cùng email cùng lúc
        db.rollback()
        raise HTTPException(status.HTTP_409_CONFLICT, EMAIL_TAKEN) from None
    db.refresh(user)
    return _token_for(user)


@router.post("/login", response_model=TokenOut)
def login(body: LoginIn, db: DbSession):
    user = db.scalar(select(User).where(User.email == body.email.lower()))
    if user is None or not verify_password(body.password, user.password_hash):
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, "Email hoặc mật khẩu không đúng")
    return _token_for(user)


@router.get("/me", response_model=UserOut)
def me(user: CurrentUser):
    return user


@router.put("/me", response_model=UserOut)
def update_me(body: UserUpdate, user: CurrentUser, db: DbSession):
    if body.display_name is not None:
        user.display_name = body.display_name
    if body.timezone is not None:
        user.timezone = body.timezone
    db.commit()
    db.refresh(user)
    return user


@router.post("/change-password", status_code=status.HTTP_204_NO_CONTENT)
def change_password(body: ChangePasswordIn, user: CurrentUser, db: DbSession):
    if not verify_password(body.old_password, user.password_hash):
        raise HTTPException(status.HTTP_400_BAD_REQUEST, "Mật khẩu cũ không đúng")
    user.password_hash = hash_password(body.new_password)
    db.commit()
    return Response(status_code=status.HTTP_204_NO_CONTENT)


# ---------- Quên mật khẩu ----------

INVALID_CODE = "Mã xác nhận không đúng hoặc đã hết hạn"


def _utc(dt: datetime) -> datetime:
    """SQLite trả về datetime không có múi giờ; mọi giá trị ở đây đều lưu theo UTC."""
    return dt if dt.tzinfo else dt.replace(tzinfo=timezone.utc)


@router.post("/forgot-password", status_code=status.HTTP_204_NO_CONTENT)
def forgot_password(body: ForgotPasswordIn, db: DbSession, background: BackgroundTasks):
    """Gửi mã 6 số tới email. Luôn trả 204 để không lộ email nào đã đăng ký."""
    user = db.scalar(select(User).where(User.email == body.email.lower()))
    if user is not None:
        now = datetime.now(timezone.utc)
        reset = db.get(PasswordReset, user.id)
        too_soon = reset is not None and now - _utc(reset.created_at) < timedelta(
            seconds=settings.RESET_CODE_RESEND_SECONDS
        )
        if not too_soon:
            code = f"{secrets.randbelow(1_000_000):06d}"
            if reset is None:
                reset = PasswordReset(user_id=user.id)
                db.add(reset)
            reset.code_hash = hash_password(code)
            reset.created_at = now
            reset.expires_at = now + timedelta(minutes=settings.RESET_CODE_EXPIRE_MINUTES)
            reset.attempts = 0
            db.commit()
            background.add_task(mailer.send_reset_code, user.email, code)
    return Response(status_code=status.HTTP_204_NO_CONTENT)


@router.post("/reset-password", response_model=TokenOut)
def reset_password(body: ResetPasswordIn, db: DbSession):
    """Đổi mật khẩu bằng mã trong email; thành công thì đăng nhập luôn."""
    user = db.scalar(select(User).where(User.email == body.email.lower()))
    reset = db.get(PasswordReset, user.id) if user is not None else None
    if (
        reset is None
        or _utc(reset.expires_at) < datetime.now(timezone.utc)
        or reset.attempts >= settings.RESET_CODE_MAX_ATTEMPTS
    ):
        raise HTTPException(status.HTTP_400_BAD_REQUEST, INVALID_CODE)

    if not verify_password(body.code, reset.code_hash):
        reset.attempts += 1
        db.commit()
        raise HTTPException(status.HTTP_400_BAD_REQUEST, INVALID_CODE)

    user.password_hash = hash_password(body.new_password)
    db.delete(reset)
    db.commit()
    return _token_for(user)
