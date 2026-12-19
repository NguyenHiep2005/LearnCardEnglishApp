# Deploy backend lên Render + Neon (miễn phí)

- **Neon**: database PostgreSQL. Gói Free không hết hạn.
- **Render**: chạy FastAPI. Gói Free tự "ngủ" sau ~15 phút không ai gọi, lần gọi kế tiếp mất ~1 phút để thức dậy.

Trước khi làm: code (kể cả file `render.yaml` ở thư mục gốc) phải được **push lên GitHub**.

## 1. Tạo database trên Neon

1. Vào https://neon.com → **Sign up** (đăng nhập bằng GitHub cho nhanh).
2. **Create project**: đặt tên `learncard`, chọn region **Asia Pacific (Singapore)**, Postgres 17.
3. Ở trang project, bấm **Connect** → chép **Connection string**, dạng:
   ```
   postgresql://neondb_owner:xxxx@ep-xxxx.ap-southeast-1.aws.neon.tech/neondb?sslmode=require
   ```
   Giữ nguyên `?sslmode=require`. Không cần đổi `postgresql://` thành `postgresql+psycopg://`, code tự đổi.

## 2. Tạo bảng + dữ liệu mẫu (chạy trên máy mình, trỏ vào Neon)

```powershell
cd backend
.venv\Scripts\activate
$env:DATABASE_URL="<connection string của Neon>"
alembic upgrade head
python -m app.seed                          # demo@learncard.app / demo123
python -m app.create_admin admin@learncard.app   # tạo tài khoản admin cho trang /admin
Remove-Item Env:DATABASE_URL                # trả lại DB local
```

(Biến môi trường `DATABASE_URL` được ưu tiên hơn file `.env`, nên chỉ cửa sổ PowerShell này trỏ vào Neon.)

## 3. Tạo server trên Render

1. Vào https://render.com → **Sign up with GitHub**, cho phép Render đọc repo `LearnCardEnglishApp`.
2. **New → Blueprint** → chọn repo → chọn nhánh có file `render.yaml` (sau khi merge thì là `main`).
3. Render đọc `render.yaml` và hỏi `DATABASE_URL`: dán connection string của Neon. `SECRET_KEY` Render tự sinh.
4. Bấm **Apply**. Đợi build xong (3–5 phút), trạng thái thành **Live**.
5. Mở `https://learncard-api.onrender.com/docs` (tên thật xem ở đầu trang service) để thử API.

Mỗi lần push lên nhánh đó, Render tự deploy lại và tự chạy `alembic upgrade head`.

> Không dùng Blueprint? **New → Web Service** rồi điền tay:
> Root Directory `backend` · Build `pip install -r requirements.txt` ·
> Start `alembic upgrade head && uvicorn app.main:app --host 0.0.0.0 --port $PORT --proxy-headers --forwarded-allow-ips "*"` ·
> Environment: `DATABASE_URL`, `SECRET_KEY` (chuỗi ngẫu nhiên dài), `PYTHON_VERSION=3.11.7` · Instance type **Free**.

## 4. Trỏ app Android vào server

Mỗi thành viên thêm vào `local.properties` (thư mục gốc dự án):

```
api.baseUrl=https://learncard-api.onrender.com/
```

Rồi **Sync Gradle** và Run. Không cần cài Python, Docker hay database nữa.
Xóa dòng đó đi thì app quay về dùng backend local (`http://10.0.2.2:8000/`).

## Lưu ý

- Lần mở app đầu tiên sau một lúc không dùng sẽ chậm ~1 phút (server đang thức dậy). Trước khi demo, mở `/docs` trước cho server thức.
- Quên mật khẩu: chưa cấu hình SMTP thì mã chỉ in ra **Logs** của service trên Render. Muốn gửi email thật thì thêm các biến `SMTP_*` (xem `.env.example`) ở tab **Environment**.
- Không commit connection string hay `SECRET_KEY` lên git.
