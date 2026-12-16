"""Gửi email. Chưa cấu hình SMTP thì chỉ ghi nội dung ra log (dùng khi phát triển)."""
import logging
import smtplib
from email.message import EmailMessage

from app.config import settings

log = logging.getLogger("uvicorn.error")


def send_email(to: str, subject: str, body: str) -> None:
    if not settings.SMTP_HOST:
        log.warning("[DEV] Chưa cấu hình SMTP, email gửi tới %s:\n%s\n%s", to, subject, body)
        return

    msg = EmailMessage()
    msg["From"] = settings.SMTP_FROM or settings.SMTP_USER
    msg["To"] = to
    msg["Subject"] = subject
    msg.set_content(body)
    try:
        with smtplib.SMTP(settings.SMTP_HOST, settings.SMTP_PORT, timeout=15) as smtp:
            smtp.starttls()
            if settings.SMTP_USER:
                smtp.login(settings.SMTP_USER, settings.SMTP_PASSWORD)
            smtp.send_message(msg)
    except (OSError, smtplib.SMTPException):
        # Chạy trong BackgroundTasks nên không báo lỗi về app được; ghi log để kiểm tra.
        log.exception("Gửi email tới %s thất bại", to)


def send_reset_code(to: str, code: str) -> None:
    minutes = settings.RESET_CODE_EXPIRE_MINUTES
    send_email(
        to,
        "LearnCard: mã đặt lại mật khẩu",
        f"Mã đặt lại mật khẩu của bạn là: {code}\n\n"
        f"Mã có hiệu lực trong {minutes} phút. Nếu bạn không yêu cầu, hãy bỏ qua email này.",
    )
