"""Cấp hoặc gỡ quyền admin (trang /admin).

    python -m app.create_admin ban@gmail.com            # tài khoản đã có: cấp quyền admin
    python -m app.create_admin admin@learncard.app      # chưa có: tạo mới, hỏi mật khẩu
    python -m app.create_admin ban@gmail.com --revoke   # gỡ quyền admin
    python -m app.create_admin --list                   # liệt kê các admin
"""
import argparse
import getpass
import sys

from sqlalchemy import select

from app.auth import hash_password
from app.database import SessionLocal
from app.models import User

MIN_PASSWORD = 6


def ask_password() -> str:
    while True:
        pw = getpass.getpass("Mật khẩu (ít nhất 6 ký tự, không hiện khi gõ): ")
        if len(pw) < MIN_PASSWORD:
            print("Mật khẩu quá ngắn.")
        elif pw != getpass.getpass("Nhập lại mật khẩu: "):
            print("Hai lần nhập không khớp.")
        else:
            return pw


def main() -> int:
    parser = argparse.ArgumentParser(description="Cấp hoặc gỡ quyền admin")
    parser.add_argument("email", nargs="?", help="email tài khoản")
    parser.add_argument("--revoke", action="store_true", help="gỡ quyền admin")
    parser.add_argument("--name", default="Admin", help="tên hiển thị khi tạo tài khoản mới")
    parser.add_argument("--list", action="store_true", help="liệt kê các tài khoản admin")
    args = parser.parse_args()

    with SessionLocal() as db:
        if args.list:
            admins = db.scalars(select(User).where(User.is_admin.is_(True)).order_by(User.id)).all()
            for u in admins:
                print(f"  #{u.id}  {u.email}  ({u.display_name})")
            print(f"Có {len(admins)} admin.")
            return 0
        if not args.email:
            parser.error("cần email (hoặc dùng --list)")

        email = args.email.strip().lower()
        user = db.scalar(select(User).where(User.email == email))

        if args.revoke:
            if user is None or not user.is_admin:
                print(f"{email} không phải admin.")
                return 1
            user.is_admin = False
            db.commit()
            print(f"Đã gỡ quyền admin của {email}.")
            return 0

        if user is None:
            print(f"Chưa có tài khoản {email}, tạo mới.")
            user = User(email=email, display_name=args.name, password_hash=hash_password(ask_password()))
            db.add(user)
        elif user.is_admin:
            print(f"{email} đã là admin.")
            return 0
        user.is_admin = True
        db.commit()
        print(f"{email} giờ là admin. Đăng nhập tại http://localhost:8000/admin bằng email và mật khẩu của tài khoản này.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
