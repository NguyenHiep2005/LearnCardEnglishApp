from fastapi import FastAPI

from app.admin import setup_admin
from app.database import SessionLocal
from app.routers import auth, cards, decks, stats, study

app = FastAPI(
    title="LearnCard English API",
    description="Backend cho app học từ vựng bằng flashcard. Bấm **Authorize** và dán `access_token` "
    "nhận được từ `/auth/login` để thử các endpoint cần đăng nhập.",
    version="1.0.0",
)

app.include_router(auth.router)
app.include_router(decks.router)
app.include_router(cards.router)
app.include_router(study.router)
app.include_router(stats.router)

setup_admin(app, SessionLocal)  # trang quản trị: http://localhost:8000/admin


@app.get("/", tags=["health"])
def health():
    return {"status": "ok"}
