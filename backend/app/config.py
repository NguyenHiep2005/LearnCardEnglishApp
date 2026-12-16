"""Cấu hình đọc từ biến môi trường hoặc file .env (đặt trong thư mục backend/)."""
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", env_file_encoding="utf-8", extra="ignore")

    DATABASE_URL: str = "postgresql+psycopg://postgres:devpass@localhost:5432/learncard"
    SECRET_KEY: str
    JWT_ALGORITHM: str = "HS256"
    ACCESS_TOKEN_EXPIRE_MINUTES: int = 60 * 24 * 7  # 7 ngày
    DEFAULT_TIMEZONE: str = "Asia/Ho_Chi_Minh"

    # Quên mật khẩu
    RESET_CODE_EXPIRE_MINUTES: int = 15
    RESET_CODE_MAX_ATTEMPTS: int = 5
    RESET_CODE_RESEND_SECONDS: int = 60

    # Gửi email (để trống SMTP_HOST thì chỉ in mã ra log của server, tiện khi phát triển)
    SMTP_HOST: str = ""
    SMTP_PORT: int = 587
    SMTP_USER: str = ""
    SMTP_PASSWORD: str = ""
    SMTP_FROM: str = ""


settings = Settings()
