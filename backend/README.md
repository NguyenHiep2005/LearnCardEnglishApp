# LearnCard English: Backend (FastAPI)

## Chạy lần đầu (Windows, PowerShell)

```powershell
# 1. Database (Docker)
docker run --name learncard-db -e POSTGRES_PASSWORD=devpass -e POSTGRES_DB=learncard -p 5432:5432 -d postgres:17
#    Những lần sau chỉ cần: docker start learncard-db

# 2. Môi trường Python
cd backend
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt

# 3. Cấu hình: chép .env.example thành .env rồi đổi SECRET_KEY
copy .env.example .env

# 4. Tạo bảng + dữ liệu mẫu
alembic upgrade head
python -m app.seed          # tài khoản demo@learncard.app / demo123

# 5. Chạy server
fastapi dev app/main.py --host 0.0.0.0
```

Mở http://localhost:8000/docs để thử API. Gọi `/auth/login`, chép `access_token`, bấm **Authorize** rồi dán token vào.

Từ máy ảo Android, gọi API qua `http://10.0.2.2:8000/`.

## Cấu trúc

```
app/
├── main.py         # tạo FastAPI, gắn router
├── config.py       # đọc .env (DATABASE_URL, SECRET_KEY, ...)
├── database.py     # engine, session, Base
├── models.py       # 5 bảng: users, decks, cards, card_progress, review_logs
├── schemas.py      # dữ liệu vào/ra (Pydantic)
├── auth.py         # argon2, JWT, get_current_user
├── permissions.py  # quyền xem / sửa bộ thẻ
├── scheduler.py    # SM-2 rút gọn + streak + "hôm nay" theo múi giờ
├── seed.py         # dữ liệu mẫu
└── routers/        # auth, decks, cards, study, stats
alembic/versions/   # migration
tests/              # pytest
```

## API

Mọi endpoint (trừ `/auth/register` và `/auth/login`) cần header `Authorization: Bearer <token>`.

| Method | Endpoint | Việc làm |
|---|---|---|
| POST | `/auth/register` | Đăng ký, trả về token và user (201; 409 nếu email trùng) |
| POST | `/auth/login` | Đăng nhập (401 nếu sai) |
| GET, PUT | `/auth/me` | Xem, sửa tên hiển thị và múi giờ |
| POST | `/auth/change-password` | Đổi mật khẩu |
| GET | `/decks?q=&scope=all\|mine\|public&limit=&offset=` | Tìm bộ thẻ: bộ của mình trước, bộ công khai sau |
| POST | `/decks` | Tạo bộ thẻ |
| GET, PUT, DELETE | `/decks/{id}` | Xem, sửa, xóa bộ thẻ |
| POST | `/decks/{id}/copy` | Sao chép bộ thẻ công khai về thành bộ riêng tư |
| GET, POST | `/decks/{id}/cards?q=` | Xem (lọc được), thêm từ |
| POST | `/decks/{id}/cards/import` | Nhập CSV UTF-8 (`word,meaning,phonetic,example`) |
| GET, PUT, DELETE | `/cards/{id}` | Xem, sửa, xóa từ |
| GET | `/decks/{id}/study?new_limit=20&review_limit=100` | Thẻ đến hạn (cũ nhất trước) và thẻ mới |
| POST | `/cards/{id}/review` body `{"rating": "again\|hard\|good\|easy"}` | Gửi đánh giá, nhận ngày ôn tiếp và streak |
| GET | `/stats` | Streak, số lần ôn, tỷ lệ nhớ 30 ngày, thẻ đến hạn, biểu đồ 7 ngày |

**Quyền truy cập:** bộ riêng tư của người khác trả về **404**, để không lộ là bộ đó có tồn tại. Bộ công khai của người khác được xem và học, nhưng sửa hoặc xóa sẽ trả về **403**.

Mỗi `DeckOut` có sẵn `card_count`, `due_count`, `new_count` và `is_owner` để app hiển thị ngay.

**Lỗi:** server trả về JSON `{"detail": "..."}`. Lỗi kiểm tra dữ liệu (422) có `detail` là một danh sách.

## Kiểm thử

```powershell
pytest                       # SQLite trong bộ nhớ, không cần Docker
# Chạy trên PostgreSQL thật (tạo DB learncard_test trước):
$env:TEST_DATABASE_URL="postgresql+psycopg://postgres:devpass@localhost:5432/learncard_test"; pytest
```

Các test bao phủ những mục ở phần 9 của README chính:
- `schedule()`
- streak: học cùng ngày, ngày kế tiếp, bỏ một ngày
- A không xem hay sửa được bộ riêng tư của B
- email trùng, sai mật khẩu, token hết hạn
- bộ thẻ rỗng

Ngoài ra còn có test cho tìm kiếm, nhập CSV, sao chép bộ thẻ và thống kê.

## Đổi database

Sửa `app/models.py`, sau đó chạy:

```
alembic revision --autogenerate -m "mo ta thay doi"
alembic upgrade head
```

Xem lại file migration vừa sinh trước khi chạy `upgrade`.
