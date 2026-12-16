# LearnCard English: ứng dụng học từ vựng bằng Flashcard

Ứng dụng Android giúp học từ vựng tiếng Anh bằng thẻ ghi nhớ và lặp lại ngắt quãng.

Thiết kế: [Figma DuoCardEnglish](https://www.figma.com/design/QB9VjxiBhHpfCTXBYgYUUO/DuoCardEnglish?node-id=0-1&p=f)

> Soạn từ mô tả chức năng, **chưa đối chiếu với nội dung Figma**.

## 1. Chức năng

- **MVP:** đăng ký/đăng nhập, CRUD bộ thẻ và từ vựng, tìm kiếm bộ thẻ, lật thẻ, đánh giá mức nhớ, lịch ôn, thống kê, streak
- **Mở rộng:** phát âm (`TextToSpeech`), nhắc học (`WorkManager`), trắc nghiệm, nhập CSV, sao chép bộ thẻ công khai, quên mật khẩu

## 2. Công nghệ

| Phần | Công nghệ |
|---|---|
| App | Java, XML layout, Android Studio |
| Kiến trúc app | MVVM (ViewModel, LiveData, Repository) |
| Gọi API | Retrofit + Gson + OkHttp |
| Backend | FastAPI (Python) |
| ORM, migration | SQLAlchemy + Alembic |
| Database | PostgreSQL |
| Xác thực | JWT (`PyJWT`), băm mật khẩu (`pwdlib[argon2]`) |

## 3. Kiến trúc

```
App Android (Java) --HTTP/JSON + JWT--> FastAPI --SQLAlchemy--> PostgreSQL
```

App **không** kết nối thẳng vào database. Việc tính lịch ôn và streak đặt ở backend.

```
learncard/
├── android/app/src/main/java/.../learncard/
│   ├── data/        # api, model, repository
│   └── ui/          # auth, home, deck, study, search, stats
└── backend/
    ├── app/
    │   ├── main.py
    │   ├── database.py
    │   ├── models.py     # bảng SQLAlchemy
    │   ├── schemas.py    # dữ liệu vào/ra (Pydantic)
    │   ├── auth.py
    │   ├── scheduler.py  # thuật toán ôn tập
    │   └── routers/      # auth, decks, cards, study, stats
    ├── tests/
    └── requirements.txt
```

## 4. Database

```sql
CREATE TABLE users (
    id             SERIAL PRIMARY KEY,
    email          VARCHAR(255) NOT NULL UNIQUE,
    password_hash  VARCHAR(255) NOT NULL,
    display_name   VARCHAR(100) NOT NULL,
    timezone       VARCHAR(50)  NOT NULL DEFAULT 'Asia/Ho_Chi_Minh',
    current_streak INT NOT NULL DEFAULT 0,
    longest_streak INT NOT NULL DEFAULT 0,
    last_study_date DATE
);

CREATE TABLE decks (
    id          SERIAL PRIMARY KEY,
    owner_id    INT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title       VARCHAR(150) NOT NULL,
    description TEXT,
    is_public   BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE cards (
    id       SERIAL PRIMARY KEY,
    deck_id  INT NOT NULL REFERENCES decks(id) ON DELETE CASCADE,
    word     VARCHAR(100) NOT NULL,
    meaning  TEXT NOT NULL,
    phonetic VARCHAR(100),
    example  TEXT
);

CREATE TABLE card_progress (
    user_id       INT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    card_id       INT NOT NULL REFERENCES cards(id) ON DELETE CASCADE,
    repetitions   INT NOT NULL DEFAULT 0,
    interval_days INT NOT NULL DEFAULT 0,
    ease_factor   REAL NOT NULL DEFAULT 2.5,
    due_date      DATE NOT NULL,
    PRIMARY KEY (user_id, card_id)
);

CREATE TABLE review_logs (
    id          SERIAL PRIMARY KEY,
    user_id     INT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    card_id     INT NOT NULL REFERENCES cards(id) ON DELETE CASCADE,
    rating      VARCHAR(5) NOT NULL CHECK (rating IN ('again','hard','good','easy')),
    reviewed_on DATE NOT NULL
);
```

Tạo bảng thật bằng Alembic; đoạn SQL trên là bản thiết kế.

## 5. API

| Method | Endpoint | Việc làm |
|---|---|---|
| POST | `/auth/register`, `/auth/login` | Đăng ký, đăng nhập (trả JWT) |
| GET | `/decks?q=` | Tìm bộ thẻ của mình và bộ công khai |
| POST | `/decks` | Tạo bộ thẻ |
| GET, PUT, DELETE | `/decks/{id}` | Xem, sửa, xóa bộ thẻ |
| GET, POST | `/decks/{id}/cards` | Xem, thêm từ |
| PUT, DELETE | `/cards/{id}` | Sửa, xóa từ |
| GET | `/decks/{id}/study` | Thẻ đến hạn và thẻ mới |
| POST | `/cards/{id}/review` | Gửi đánh giá, nhận ngày ôn tiếp |
| GET | `/stats` | Streak, số thẻ ôn, tỷ lệ nhớ |

Mọi endpoint (trừ đăng ký, đăng nhập) phải kiểm tra JWT. Sửa và xóa phải kiểm tra đúng chủ sở hữu; xem và học chỉ cho bộ của mình hoặc bộ công khai.

## 6. Thuật toán ôn tập (`scheduler.py`)

Bản đơn giản hóa từ SM-2.

```python
def schedule(repetitions: int, interval_days: int, ease: float, rating: str):
    """Trả về (repetitions, interval_days, ease) mới."""
    delta = {"again": -0.2, "hard": -0.15, "good": 0.0, "easy": 0.15}[rating]
    ease = max(1.3, ease + delta)

    if rating == "again":
        return 0, 0, ease

    if rating == "hard":
        interval = max(1, round(interval_days * 1.2))
    elif rating == "good":
        interval = {0: 1, 1: 3}.get(repetitions, max(1, round(interval_days * ease)))
    else:  # easy
        interval = {0: 4, 1: 7}.get(repetitions, max(1, round(interval_days * ease * 1.3)))

    return repetitions + 1, interval, ease
```

`due_date = hôm nay + interval_days`, với "hôm nay" tính theo `users.timezone`.

**Streak:** học lần đầu trong ngày: nếu `last_study_date` là hôm qua thì +1, ngược lại đặt bằng 1. Khi hiển thị, nếu ngày học cuối cũ hơn hôm qua thì trả về 0.

## 7. Lộ trình

| GĐ | Công việc | Xong khi |
|---|---|---|
| 0 | Học Java cơ bản, Python cơ bản, SQL (`SELECT`, `INSERT`, `UPDATE`, `DELETE`, `JOIN`) | Tự viết được truy vấn 2 bảng |
| 1 | Rà Figma, chốt database và API | Có sơ đồ và danh sách endpoint |
| 2 | FastAPI + PostgreSQL: đăng ký, đăng nhập | Thử được trên `/docs` |
| 3 | API CRUD bộ thẻ, từ, tìm kiếm | Thử được trên `/docs` |
| 4 | Giao diện Android với dữ liệu giả | Bấm qua được mọi màn hình |
| 5 | Nối app với API | Đăng nhập và CRUD chạy thật |
| 6 | Lật thẻ, lịch ôn, streak, thống kê | Đủ MVP |
| 7 | Kiểm thử, chức năng mở rộng, báo cáo | Demo được |

## 8. Chạy thử

**Database** (cần Docker):

```bash
docker run --name learncard-db -e POSTGRES_PASSWORD=devpass \
  -e POSTGRES_DB=learncard -p 5432:5432 -d postgres
```

**Backend** (sau khi đã viết code):

```bash
cd backend
python -m venv .venv
source .venv/bin/activate      # Windows: .venv\Scripts\activate
pip install "fastapi[standard]" sqlalchemy alembic "psycopg[binary]" pyjwt "pwdlib[argon2]"
fastapi dev app/main.py
```

File `.env` (không đưa lên Git), và code phải tự đọc file này:

```
DATABASE_URL=postgresql+psycopg://postgres:devpass@localhost:5432/learncard
SECRET_KEY=<chuoi-ngau-nhien-dai>
```

**Android:** máy ảo gọi backend trên máy tính qua `http://10.0.2.2:8000/`. Địa chỉ này là mặc định trong `app/build.gradle.kts`; với điện thoại thật, thêm dòng `api.baseUrl=http://<IP-LAN>:8000/` vào `local.properties` rồi build lại. Cần cấp quyền `INTERNET` và cho phép HTTP (cleartext) ở bản debug. Điện thoại thật dùng địa chỉ IP LAN của máy tính và chạy `fastapi dev app/main.py --host 0.0.0.0`.

## 9. Kiểm thử

- [ ] `schedule()`: thẻ mới chọn `good` → 1 ngày; tiếp `good` → 3 ngày; `again` → 0 ngày
- [ ] Streak: cùng ngày, ngày kế tiếp, bỏ một ngày
- [ ] Người dùng A không xem, sửa được bộ riêng tư của B
- [ ] Email trùng, sai mật khẩu, token hết hạn
- [ ] Mất mạng, bộ thẻ rỗng
