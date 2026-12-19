# LearnCard English

Ứng dụng Android học từ vựng tiếng Anh bằng **flashcard** và **lặp lại ngắt quãng** (spaced repetition).
App viết bằng Java, backend viết bằng FastAPI (Python) với cơ sở dữ liệu PostgreSQL.

- Mã nguồn: https://github.com/NguyenHiep2005/LearnCardEnglishApp

---

## Mục lục

1. [Chức năng](#1-chức-năng)
2. [Công nghệ](#2-công-nghệ)
3. [Kiến trúc và cấu trúc thư mục](#3-kiến-trúc-và-cấu-trúc-thư-mục)
4. [Chọn cách chạy](#4-chọn-cách-chạy)
5. [Cách A: Chạy app với server đã deploy (dễ nhất)](#5-cách-a-chạy-app-với-server-đã-deploy-dễ-nhất)
6. [Cách B: Chạy toàn bộ trên máy mình](#6-cách-b-chạy-toàn-bộ-trên-máy-mình)
7. [Tài khoản dùng thử](#7-tài-khoản-dùng-thử)
8. [Kiểm thử](#8-kiểm-thử)
9. [Deploy lên Render + Neon](#9-deploy-lên-render--neon)
10. [Xử lý lỗi thường gặp](#10-xử-lý-lỗi-thường-gặp)
11. [Tài liệu kỹ thuật](#11-tài-liệu-kỹ-thuật)

---

## 1. Chức năng

**Học tập**
- Đăng ký, đăng nhập, quên mật khẩu bằng mã 6 số gửi qua email
- Tạo, sửa, xóa **bộ thẻ** và **từ vựng** (từ, nghĩa, phiên âm, ví dụ)
- Tìm kiếm bộ thẻ, chia sẻ bộ thẻ công khai, sao chép bộ thẻ công khai của người khác về dùng
- **Lật thẻ** để học, đánh giá mức nhớ (`Again / Hard / Good / Easy`). Server tự tính ngày ôn tiếp theo bằng thuật toán SM-2 rút gọn.
- **Trắc nghiệm** từ vựng
- **Phát âm** bằng TextToSpeech, chọn được giọng Anh–Mỹ (US) hoặc Anh–Anh (UK)

**Theo dõi**
- **Thống kê**: chuỗi ngày học (streak), số lần ôn, tỷ lệ nhớ, biểu đồ 7 ngày
- **Nhắc học** hằng ngày bằng thông báo (WorkManager)
- Chế độ sáng/tối

**Quản trị**
- Trang web `/admin` để quản lý người dùng, bộ thẻ, từ vựng

## 2. Công nghệ

| Phần | Công nghệ |
|---|---|
| App Android | Java 11, XML layout, minSdk 24 (Android 7.0), targetSdk 35 |
| Kiến trúc app | MVVM: ViewModel, LiveData, Repository |
| Gọi API | Retrofit 2 + Gson + OkHttp |
| Nhắc học | WorkManager |
| Backend | Python 3.11, FastAPI |
| ORM, migration | SQLAlchemy 2 + Alembic |
| Database | PostgreSQL 17 |
| Xác thực | JWT (`PyJWT`), băm mật khẩu Argon2 (`pwdlib`) |
| Trang quản trị | `sqladmin` |
| Kiểm thử | JUnit (app), pytest (backend) |
| Deploy | Render (server) + Neon (database), đều có gói miễn phí |

## 3. Kiến trúc và cấu trúc thư mục

```
┌──────────────┐   HTTP/JSON + JWT   ┌──────────────┐   SQLAlchemy   ┌──────────────┐
│ App Android  │ ──────────────────► │   FastAPI    │ ─────────────► │  PostgreSQL  │
│   (Java)     │ ◄────────────────── │  (backend/)  │ ◄───────────── │              │
└──────────────┘                     └──────────────┘                └──────────────┘
```

App **không** kết nối thẳng vào database. Mọi logic quan trọng, như tính lịch ôn, streak và kiểm tra quyền, đều nằm ở backend.

```
project_andoird/
├── app/                                   # ỨNG DỤNG ANDROID
│   ├── build.gradle.kts                   # cấu hình build, đọc api.baseUrl từ local.properties
│   └── src/main/java/com/example/myapplication/
│       ├── LearnCardApp.java              # Application: cài đặt chung
│       ├── MainActivity.java              # màn hình chính có thanh tab dưới
│       ├── data/
│       │   ├── api/                       # ApiClient (Retrofit), ApiService (danh sách endpoint)
│       │   ├── model/                     # DTO nhận/gửi lên server
│       │   ├── Repository.java            # nơi duy nhất gọi API
│       │   └── SessionManager.java        # lưu token và cài đặt (SharedPreferences)
│       ├── reminder/                      # nhắc học hằng ngày (WorkManager)
│       └── ui/
│           ├── auth/                      # đăng nhập, đăng ký, quên mật khẩu
│           ├── home/                      # trang chủ
│           ├── library/                   # thư viện bộ thẻ
│           ├── deck/                      # chi tiết bộ thẻ, thêm/sửa từ
│           ├── study/                     # lật thẻ học
│           ├── quiz/                      # trắc nghiệm
│           ├── stats/                     # thống kê
│           ├── profile/                   # hồ sơ, cài đặt
│           └── common/                    # tiện ích dùng chung (phát âm, màu, ...)
│
├── backend/                               # SERVER FASTAPI
│   ├── app/
│   │   ├── main.py                        # tạo app FastAPI, gắn các router
│   │   ├── config.py                      # đọc biến môi trường / file .env
│   │   ├── models.py                      # các bảng database
│   │   ├── schemas.py                     # dữ liệu vào/ra (Pydantic)
│   │   ├── scheduler.py                   # thuật toán ôn tập + streak
│   │   ├── routers/                       # auth, decks, cards, study, stats
│   │   ├── admin.py                       # trang /admin
│   │   ├── seed.py, seed_fake.py          # tạo dữ liệu mẫu
│   │   └── create_admin.py                # tạo / cấp quyền admin
│   ├── alembic/versions/                  # các migration tạo bảng
│   ├── tests/                             # test pytest
│   ├── requirements.txt
│   ├── .env.example                       # mẫu file cấu hình
│   ├── README.md                          # tài liệu chi tiết backend + API
│   └── DEPLOY.md                          # hướng dẫn deploy chi tiết
│
├── render.yaml                            # cấu hình deploy (Render Blueprint)
├── local.properties                       # (tự tạo, KHÔNG commit) đường dẫn SDK + địa chỉ API
└── README.md                              # file này
```

## 4. Chọn cách chạy

| | **Cách A: Dùng server đã deploy** | **Cách B: Chạy toàn bộ trên máy** |
|---|---|---|
| Dành cho | Người chỉ cần chạy app, test giao diện, demo | Người sửa backend hoặc database |
| Cần cài | Android Studio | Android Studio + Python 3.11 + Docker |
| Thời gian | ~10 phút | ~30 phút |
| Database | Dùng chung database trên mạng (Neon) | Database riêng trên máy |

Nếu không định sửa code backend, hãy chọn **Cách A**.

---

## 5. Cách A: Chạy app với server đã deploy (dễ nhất)

### Bước 1: Cài Android Studio

Tải bản mới nhất tại https://developer.android.com/studio rồi cài với tùy chọn mặc định.
Android Studio đã có sẵn JDK, bạn không cần cài Java riêng.

### Bước 2: Lấy mã nguồn

```bash
git clone https://github.com/NguyenHiep2005/LearnCardEnglishApp.git
```

Hoặc trên GitHub, bấm **Code → Download ZIP** rồi giải nén.

### Bước 3: Mở dự án

1. Mở Android Studio → **Open** → chọn **thư mục gốc** của dự án (thư mục chứa `settings.gradle.kts`).
   Không chọn thư mục `app/`.
2. Đợi Android Studio **Gradle Sync**, xem thanh tiến trình ở góc dưới bên phải. Lần đầu mất 5–15 phút vì phải tải thư viện.
3. Nếu có thông báo thiếu SDK, bấm vào link trong thông báo để cài.

### Bước 4: Trỏ app vào server

Mở file `local.properties` ở **thư mục gốc**. Android Studio tự tạo file này sau lần sync đầu, trong đó đã có dòng `sdk.dir=...`.
Thêm dòng sau vào cuối file:

```properties
api.baseUrl=https://learncard-api-bcd7.onrender.com/
```

> - Đây là địa chỉ server chính thức của dự án. Mở thử https://learncard-api-bcd7.onrender.com/docs trên trình duyệt để kiểm tra server.
> - **Bắt buộc** có dấu `/` ở cuối.
> - `local.properties` không được đưa lên Git. Mỗi người tự thêm dòng này trên máy mình.

Sau đó bấm **File → Sync Project with Gradle Files**.

### Bước 5: Chạy app

1. Chọn thiết bị:
   - **Máy ảo:** **Tools → Device Manager → Create Virtual Device**, chọn một máy như Pixel 7, image API 34 hoặc 35, rồi **Finish**.
   - **Điện thoại thật:** bật **Tùy chọn nhà phát triển** và **Gỡ lỗi USB**, rồi cắm cáp vào máy tính.
2. Bấm nút **Run ▶** (Shift + F10).
3. Đăng nhập bằng [tài khoản dùng thử](#7-tài-khoản-dùng-thử) hoặc tự đăng ký.

> Server dùng gói miễn phí của Render nên **tự "ngủ" sau 15 phút** không có ai dùng.
> Lần gọi đầu tiên sau đó mất **khoảng 1 phút**. App vẫn chờ được, bạn chỉ cần đợi.
> Trước khi demo, mở `https://<địa-chỉ-server>/docs` trên trình duyệt cho server chạy sẵn.

---

## 6. Cách B: Chạy toàn bộ trên máy mình

Gồm 3 phần, làm theo thứ tự: **Database → Backend → App**.

### Yêu cầu

| Phần mềm | Phiên bản | Tải |
|---|---|---|
| Android Studio | mới nhất | https://developer.android.com/studio |
| Python | **3.11** (3.12 cũng chạy được) | https://www.python.org/downloads/ (Windows: tích **Add python.exe to PATH** khi cài) |
| Docker Desktop | mới nhất | https://www.docker.com/products/docker-desktop/ |
| Git | bất kỳ | https://git-scm.com/ |

> Không muốn dùng Docker? Có thể cài PostgreSQL trực tiếp (https://www.postgresql.org/download/), tạo database `learncard` với user `postgres`, mật khẩu `devpass`.

Các lệnh dưới đây viết cho **Windows PowerShell**. Lệnh cho macOS/Linux được ghi chú bên cạnh nếu khác.

### Bước 1: Chạy database PostgreSQL

Mở Docker Desktop và đợi nó khởi động xong, rồi chạy:

```powershell
docker run --name learncard-db -e POSTGRES_PASSWORD=devpass -e POSTGRES_DB=learncard -p 5432:5432 -d postgres:17
```

Lệnh này chỉ cần chạy **một lần**. Những lần sau, khi bật lại máy, chỉ cần:

```powershell
docker start learncard-db
```

### Bước 2: Cài và chạy backend

```powershell
cd backend

# 1. Tạo môi trường Python riêng cho dự án
python -m venv .venv
.venv\Scripts\activate                 # macOS/Linux: source .venv/bin/activate
# Đầu dòng lệnh hiện (.venv) là đã vào môi trường

# 2. Cài thư viện
$env:PYTHONUTF8=1                      # tránh lỗi đọc comment tiếng Việt trên Windows (xem mục 10)
pip install -r requirements.txt

# 3. Tạo file cấu hình .env từ file mẫu
copy .env.example .env                 # macOS/Linux: cp .env.example .env
```

Mở file `backend/.env` và đổi `SECRET_KEY` thành một chuỗi ngẫu nhiên dài. Có thể tạo chuỗi bằng lệnh:

```powershell
python -c "import secrets; print(secrets.token_urlsafe(48))"
```

Các giá trị còn lại giữ nguyên nếu bạn chạy database bằng lệnh Docker ở bước 1.

```powershell
# 4. Tạo bảng trong database
alembic upgrade head

# 5. Tạo dữ liệu mẫu
python -m app.seed                     # tài khoản demo@learncard.app / demo123 + vài bộ thẻ
python -m app.seed_fake                # (tùy chọn) 30 người dùng giả + lịch sử ôn 60 ngày

# 6. (tùy chọn) Tạo tài khoản admin cho trang /admin
python -m app.create_admin admin@learncard.app    # script sẽ hỏi mật khẩu

# 7. Chạy server
fastapi dev app/main.py --host 0.0.0.0
```

Kiểm tra: mở http://localhost:8000/docs trên trình duyệt. Nếu thấy trang Swagger liệt kê các API thì backend đã chạy.

> Giữ nguyên cửa sổ đang chạy server. Mở cửa sổ khác nếu cần gõ lệnh.
> **Những lần sau** chỉ cần: `docker start learncard-db` → `cd backend` → `.venv\Scripts\activate` → `fastapi dev app/main.py --host 0.0.0.0`.

### Bước 3: Chạy app Android

Làm giống [Cách A](#5-cách-a-chạy-app-với-server-đã-deploy-dễ-nhất) bước 1–3 và 5. Riêng **bước 4** thì làm như sau:

- **Chạy trên máy ảo:** **không** thêm gì vào `local.properties`.
  App mặc định gọi `http://10.0.2.2:8000/`. Trong máy ảo, `10.0.2.2` chính là `localhost` của máy tính.
  Nếu trước đó đã thêm dòng `api.baseUrl=...` thì xóa đi.

- **Chạy trên điện thoại thật:** điện thoại và máy tính phải **dùng chung một mạng Wi-Fi**.
  1. Lấy IP LAN của máy tính: chạy `ipconfig` (Windows) hoặc `ifconfig` (macOS/Linux) và tìm dòng **IPv4 Address**, ví dụ `192.168.1.10`.
  2. Thêm vào `local.properties`:
     ```properties
     api.baseUrl=http://192.168.1.10:8000/
     ```
  3. Server phải chạy với `--host 0.0.0.0` như ở bước 2. Nếu Windows Firewall hỏi thì chọn **Allow**.

Sau khi sửa `local.properties`, luôn **Sync Gradle** rồi Run lại.

> Bản **debug** cho phép gọi qua `http://` không mã hóa (xem `app/src/debug/AndroidManifest.xml`). Bản **release** chỉ gọi được `https://`, tức server đã deploy.

---

## 7. Tài khoản dùng thử

**Trên server đã deploy** (Cách A), có sẵn tài khoản sau. Bạn cũng có thể tự đăng ký tài khoản mới ngay trong app.

| Tài khoản | Mật khẩu | Ghi chú |
|---|---|---|
| `demo@learncard.app` | `demo123` | Tài khoản **Admin**, có sẵn bộ thẻ mẫu. Đăng nhập được cả app lẫn trang `/admin` |
| `an.bui1@seed.example.com` | `123456` | Người dùng thường, có sẵn lịch sử ôn tập để xem trang thống kê. Còn 29 tài khoản giả khác cùng mật khẩu, xem email trên trang `/admin` |

**Khi chạy trên máy** (Cách B), database mới tạo thì **chưa có** tài khoản nào. Tạo bằng các lệnh:

| Lệnh | Tạo ra |
|---|---|
| `python -m app.seed` | `demo@learncard.app` / `demo123`, có bộ thẻ mẫu |
| `python -m app.seed_fake` | 30 người dùng giả (ví dụ `an.bui1@seed.example.com`), mật khẩu `123456` |
| `python -m app.create_admin <email>` | Cấp quyền admin cho email đó, hoặc tạo mới nếu chưa có |

**Thử API bằng trình duyệt:** mở `/docs` → gọi `POST /auth/login` → chép `access_token` → bấm **Authorize** (góc phải trên) → dán token vào. Sau đó gọi được mọi API.

---

## 8. Kiểm thử

**Backend.** Test chạy trên SQLite trong bộ nhớ nên không cần Docker hay database:

```powershell
cd backend
.venv\Scripts\activate
pytest
```

Kết quả mong đợi: `54 passed`.

**App Android** (unit test, ví dụ phần tạo câu trắc nghiệm):

```powershell
.\gradlew test          # macOS/Linux: ./gradlew test
```

Hoặc trong Android Studio: chuột phải thư mục `app/src/test` → **Run 'Tests in ...'**.

---

## 9. Deploy lên Render + Neon

Server đang chạy trên **Render** (gói Free), database nằm trên **Neon** (gói Free, không hết hạn).

Tóm tắt các bước:
1. **Neon**: tạo project → **Connect** → chép *Connection string* (dạng `postgresql://...neon.tech/neondb?sslmode=require`).
2. **Render**: **New → Blueprint** → chọn repo → nhánh `main` → *Blueprint Path* để `render.yaml`.
3. Khi Render hỏi `DATABASE_URL`, dán connection string của Neon vào. `SECRET_KEY` Render tự tạo.
4. Bấm **Apply** và đợi trạng thái chuyển sang **Live**.
5. Tạo dữ liệu mẫu trên Neon: chạy `python -m app.seed` trên máy, với `$env:DATABASE_URL` trỏ vào Neon.

Mỗi lần **push lên nhánh `main`**, Render tự deploy lại và tự chạy `alembic upgrade head`.

Hướng dẫn đầy đủ, có cả lệnh cụ thể: [`backend/DEPLOY.md`](backend/DEPLOY.md)

> Không bao giờ commit connection string, `SECRET_KEY` hay file `.env` lên Git.

---

## 10. Xử lý lỗi thường gặp

### Backend

| Lỗi | Cách sửa |
|---|---|
| `'python' is not recognized...` | Cài lại Python và tích **Add python.exe to PATH**, hoặc dùng lệnh `py` thay cho `python`. |
| `.venv\Scripts\activate` báo *running scripts is disabled* | Chạy `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` một lần, rồi thử lại. |
| `pip install` báo `UnicodeDecodeError: 'charmap' codec...` | Windows đọc `requirements.txt` sai bảng mã. Chạy `$env:PYTHONUTF8=1` trước `pip install`. |
| `connection refused` / `Is the server running on host "localhost"...` | Database chưa chạy. Mở Docker Desktop rồi chạy `docker start learncard-db`. |
| `docker: ... port is already allocated` | Cổng 5432 đang có PostgreSQL khác chiếm. Tắt nó đi, hoặc đổi thành `-p 5433:5432` và sửa cổng trong `.env` cho khớp. |
| `password authentication failed` | Mật khẩu trong `.env` không khớp với `POSTGRES_PASSWORD` lúc tạo container. |
| `relation "users" does not exist` | Chưa tạo bảng. Chạy `alembic upgrade head`. |
| Đăng nhập `demo@learncard.app` báo sai | Chưa có dữ liệu mẫu. Chạy `python -m app.seed`. |
| Quên mật khẩu nhưng không nhận được email | Chưa cấu hình SMTP thì mã **chỉ in ra cửa sổ chạy server** (hoặc tab **Logs** trên Render). Muốn gửi email thật, điền các biến `SMTP_*` theo `.env.example`. |

### App Android

| Lỗi | Cách sửa |
|---|---|
| Gradle Sync lỗi / tải thư viện quá lâu | Kiểm tra mạng, rồi **File → Invalidate Caches → Restart**. Lần đầu tải chậm là bình thường. |
| `SDK location not found` | Mở dự án bằng Android Studio một lần để nó tự tạo `local.properties` có dòng `sdk.dir`. |
| App báo **lỗi mạng / không kết nối được** | Kiểm tra theo thứ tự: (1) Server có đang chạy không (mở `/docs` trên trình duyệt)? (2) `api.baseUrl` trong `local.properties` đã đúng và có `/` ở cuối chưa? (3) Đã **Sync Gradle** và Run lại sau khi sửa chưa? |
| Máy ảo không gọi được `localhost:8000` | Trong máy ảo, `localhost` là chính máy ảo. Phải dùng `10.0.2.2`, cũng là giá trị mặc định khi **không** đặt `api.baseUrl`. |
| Điện thoại thật không gọi được server trên máy tính | Kiểm tra chung Wi-Fi, IP LAN đúng, server chạy với `--host 0.0.0.0`, firewall cho phép cổng 8000. |
| Lần mở app đầu tiên rất chậm (khi dùng server Render) | Server đang "thức dậy" sau khi ngủ, mất khoảng 1 phút. Đây là giới hạn của gói miễn phí. |
| Bị đăng xuất đột ngột | Token đã hết hạn (mặc định 7 ngày). Đăng nhập lại. |
| Không nghe được phát âm | Vào **Cài đặt Android → Chuyển văn bản thành giọng nói**, cài dữ liệu giọng tiếng Anh. |

---

## 11. Tài liệu kỹ thuật

- [`backend/README.md`](backend/README.md): danh sách **toàn bộ API**, quyền truy cập, trang admin, quên mật khẩu, cách đổi database.
- [`backend/DEPLOY.md`](backend/DEPLOY.md): deploy chi tiết lên Render + Neon.
- Tài liệu API tương tác: mở `/docs` trên server đang chạy.

### Các bảng trong database

| Bảng | Lưu gì |
|---|---|
| `users` | Tài khoản, múi giờ, streak, quyền admin |
| `decks` | Bộ thẻ (chủ sở hữu, tiêu đề, công khai hay riêng tư) |
| `cards` | Từ vựng: từ, nghĩa, phiên âm, ví dụ |
| `card_progress` | Tiến độ học từng thẻ của từng người: số lần nhớ, khoảng cách ôn, hệ số dễ, ngày ôn tiếp |
| `review_logs` | Lịch sử mỗi lần ôn, dùng cho thống kê |
| `password_resets` | Mã quên mật khẩu (chỉ lưu bản băm) |

Bảng được tạo bằng Alembic (`backend/alembic/versions/`). Không tạo bảng bằng tay.

### Thuật toán ôn tập (`backend/app/scheduler.py`)

Bản rút gọn của **SM-2**. Mỗi lần người dùng đánh giá một thẻ:

| Đánh giá | Khoảng cách tới lần ôn sau | Hệ số dễ (ease) |
|---|---|---|
| **Again** (quên) | Ôn lại ngay trong ngày, đếm lại từ đầu | −0.20 |
| **Hard** (khó) | Khoảng cũ × 1.2 | −0.15 |
| **Good** (nhớ) | Lần 1: 1 ngày → lần 2: 3 ngày → sau đó: khoảng cũ × ease | giữ nguyên |
| **Easy** (dễ) | Lần 1: 4 ngày → lần 2: 7 ngày → sau đó: khoảng cũ × ease × 1.3 | +0.15 |

Hệ số dễ không bao giờ thấp hơn 1.3. "Hôm nay" được tính theo **múi giờ của người dùng** (mặc định `Asia/Ho_Chi_Minh`).

**Streak:** lần học đầu tiên trong ngày sẽ cộng 1 nếu hôm qua có học, ngược lại đặt lại về 1. Nếu bỏ qua trọn một ngày, streak hiển thị là 0.
