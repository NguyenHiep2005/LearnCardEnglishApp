"""Sinh nhiều dữ liệu giả để thử giao diện và hiệu năng.

    python -m app.seed_fake                 # 30 người dùng, mô phỏng 60 ngày học
    python -m app.seed_fake --users 100 --days 120
    python -m app.seed_fake --reset         # xóa dữ liệu giả cũ rồi sinh lại
    python -m app.seed_fake --delete        # chỉ xóa dữ liệu giả

Mọi tài khoản giả có email đuôi @seed.example.com, mật khẩu 123456.
Script chỉ đụng vào các tài khoản đó; tài khoản demo và tài khoản thật được giữ nguyên.
Lịch sử ôn tập được mô phỏng bằng chính thuật toán trong app/scheduler.py,
nên card_progress, review_logs và streak khớp với nhau như khi dùng app thật.
"""
import argparse
import random
import unicodedata
from datetime import date, datetime, timedelta, timezone

from sqlalchemy import delete, func, insert, select

from app.auth import hash_password
from app.database import SessionLocal
from app.models import Card, CardProgress, Deck, ReviewLog, User
from app.scheduler import schedule, updated_streak

FAKE_DOMAIN = "seed.example.com"
FAKE_PASSWORD = "123456"

LAST_NAMES = ["Nguyễn", "Trần", "Lê", "Phạm", "Hoàng", "Huỳnh", "Phan", "Vũ", "Võ", "Đặng", "Bùi", "Đỗ", "Ngô", "Dương"]
MIDDLE_NAMES = ["Văn", "Thị", "Minh", "Ngọc", "Thanh", "Hữu", "Đức", "Thu", "Quốc", "Bảo", "Gia", "Anh"]
FIRST_NAMES = [
    "An", "Bình", "Châu", "Dũng", "Giang", "Hà", "Hiếu", "Hùng", "Khánh", "Linh", "Long", "Mai",
    "Nam", "Nhung", "Phong", "Phúc", "Quân", "Sơn", "Tâm", "Thảo", "Trang", "Tuấn", "Vy", "Yến",
]

# Chủ đề -> (mô tả, [(từ, nghĩa, phiên âm, ví dụ)])
THEMES: dict[str, tuple[str, list[tuple[str, str, str, str]]]] = {
    "Food & Drink - Đồ ăn": ("Từ vựng về đồ ăn, thức uống", [
        ("bread", "bánh mì", "/bred/", "I eat bread for breakfast."),
        ("rice", "cơm, gạo", "/raɪs/", "Rice is the main food in Vietnam."),
        ("noodle", "mì, bún", "/ˈnuː.dəl/", "She cooked a bowl of noodles."),
        ("vegetable", "rau củ", "/ˈvedʒ.tə.bəl/", "Eat more vegetables every day."),
        ("beef", "thịt bò", "/biːf/", "This soup is made with beef."),
        ("chicken", "thịt gà", "/ˈtʃɪk.ɪn/", "We had fried chicken for dinner."),
        ("juice", "nước ép", "/dʒuːs/", "Would you like some orange juice?"),
        ("salty", "mặn", "/ˈsɒl.ti/", "The soup is too salty."),
        ("spicy", "cay", "/ˈspaɪ.si/", "Thai food is often spicy."),
        ("dessert", "món tráng miệng", "/dɪˈzɜːt/", "Ice cream is my favourite dessert."),
        ("recipe", "công thức nấu ăn", "/ˈres.ɪ.pi/", "Can you share the recipe?"),
        ("ingredient", "nguyên liệu", "/ɪnˈɡriː.di.ənt/", "Flour is the main ingredient."),
        ("boil", "luộc, đun sôi", "/bɔɪl/", "Boil the eggs for ten minutes."),
        ("fry", "chiên, rán", "/fraɪ/", "Fry the onions until golden."),
        ("delicious", "ngon", "/dɪˈlɪʃ.əs/", "This cake is delicious."),
        ("hungry", "đói", "/ˈhʌŋ.ɡri/", "I'm hungry, let's eat."),
    ]),
    "Travel - Du lịch": ("Từ vựng dùng khi đi du lịch", [
        ("airport", "sân bay", "/ˈeə.pɔːt/", "We arrived at the airport early."),
        ("passport", "hộ chiếu", "/ˈpɑːs.pɔːt/", "Don't forget your passport."),
        ("luggage", "hành lý", "/ˈlʌɡ.ɪdʒ/", "My luggage is too heavy."),
        ("ticket", "vé", "/ˈtɪk.ɪt/", "I bought a train ticket online."),
        ("journey", "chuyến đi", "/ˈdʒɜː.ni/", "The journey took five hours."),
        ("destination", "điểm đến", "/ˌdes.tɪˈneɪ.ʃən/", "Da Nang is a popular destination."),
        ("souvenir", "quà lưu niệm", "/ˌsuː.vənˈɪər/", "I bought a souvenir for my mom."),
        ("reservation", "sự đặt chỗ", "/ˌrez.əˈveɪ.ʃən/", "I have a reservation for two nights."),
        ("departure", "sự khởi hành", "/dɪˈpɑː.tʃər/", "Departure is at 8 a.m."),
        ("arrival", "sự đến nơi", "/əˈraɪ.vəl/", "Check the arrival time on the board."),
        ("guide", "hướng dẫn viên", "/ɡaɪd/", "Our guide spoke excellent English."),
        ("map", "bản đồ", "/mæp/", "Let's look at the map."),
        ("abroad", "ở nước ngoài", "/əˈbrɔːd/", "She wants to study abroad."),
        ("currency", "tiền tệ", "/ˈkʌr.ən.si/", "What currency do they use in Japan?"),
        ("sightseeing", "tham quan", "/ˈsaɪtˌsiː.ɪŋ/", "We went sightseeing in Hue."),
    ]),
    "Jobs - Nghề nghiệp": ("Tên các nghề và từ liên quan đến công việc", [
        ("teacher", "giáo viên", "/ˈtiː.tʃər/", "My mother is a teacher."),
        ("doctor", "bác sĩ", "/ˈdɒk.tər/", "You should see a doctor."),
        ("engineer", "kỹ sư", "/ˌen.dʒɪˈnɪər/", "He works as a software engineer."),
        ("nurse", "y tá", "/nɜːs/", "The nurse checked my temperature."),
        ("lawyer", "luật sư", "/ˈlɔɪ.ər/", "She hired a lawyer."),
        ("farmer", "nông dân", "/ˈfɑː.mər/", "The farmer grows rice."),
        ("accountant", "kế toán", "/əˈkaʊn.tənt/", "The accountant checked the numbers."),
        ("salary", "lương", "/ˈsæl.ər.i/", "He gets a good salary."),
        ("interview", "phỏng vấn", "/ˈɪn.tə.vjuː/", "I have a job interview tomorrow."),
        ("colleague", "đồng nghiệp", "/ˈkɒl.iːɡ/", "My colleagues are very friendly."),
        ("manager", "quản lý", "/ˈmæn.ɪ.dʒər/", "Ask your manager for permission."),
        ("deadline", "hạn chót", "/ˈded.laɪn/", "The deadline is next Friday."),
        ("promotion", "sự thăng chức", "/prəˈməʊ.ʃən/", "She got a promotion last month."),
        ("resign", "từ chức, nghỉ việc", "/rɪˈzaɪn/", "He decided to resign."),
    ]),
    "Weather - Thời tiết": ("Từ vựng về thời tiết và khí hậu", [
        ("sunny", "nắng", "/ˈsʌn.i/", "It's sunny today."),
        ("rainy", "mưa", "/ˈreɪ.ni/", "I don't like rainy days."),
        ("cloudy", "nhiều mây", "/ˈklaʊ.di/", "The sky is cloudy."),
        ("windy", "nhiều gió", "/ˈwɪn.di/", "It's too windy to go out."),
        ("storm", "cơn bão", "/stɔːm/", "A storm is coming."),
        ("thunder", "sấm", "/ˈθʌn.dər/", "The thunder woke me up."),
        ("lightning", "tia chớp", "/ˈlaɪt.nɪŋ/", "Lightning lit up the sky."),
        ("humid", "ẩm ướt", "/ˈhjuː.mɪd/", "Saigon is hot and humid."),
        ("temperature", "nhiệt độ", "/ˈtem.prə.tʃər/", "The temperature dropped quickly."),
        ("forecast", "dự báo", "/ˈfɔː.kɑːst/", "Check the weather forecast."),
        ("flood", "lũ lụt", "/flʌd/", "The flood damaged many houses."),
        ("drought", "hạn hán", "/draʊt/", "The drought lasted for months."),
        ("freezing", "lạnh cóng", "/ˈfriː.zɪŋ/", "It's freezing outside."),
    ]),
    "Family - Gia đình": ("Các thành viên và mối quan hệ trong gia đình", [
        ("parents", "bố mẹ", "/ˈpeə.rənts/", "My parents live in Hanoi."),
        ("sibling", "anh chị em ruột", "/ˈsɪb.lɪŋ/", "Do you have any siblings?"),
        ("cousin", "anh chị em họ", "/ˈkʌz.ən/", "My cousin is visiting us."),
        ("nephew", "cháu trai", "/ˈnef.juː/", "My nephew is five years old."),
        ("niece", "cháu gái", "/niːs/", "My niece loves drawing."),
        ("grandparents", "ông bà", "/ˈɡræn.peə.rənts/", "I visit my grandparents every Tet."),
        ("husband", "chồng", "/ˈhʌz.bənd/", "Her husband is a chef."),
        ("wife", "vợ", "/waɪf/", "His wife works at a bank."),
        ("twin", "sinh đôi", "/twɪn/", "They are twins."),
        ("relative", "họ hàng", "/ˈrel.ə.tɪv/", "Many relatives came to the wedding."),
        ("raise", "nuôi nấng", "/reɪz/", "She raised three children."),
        ("divorce", "ly hôn", "/dɪˈvɔːs/", "They got divorced last year."),
    ]),
    "Technology - Công nghệ": ("Từ vựng công nghệ thông dụng", [
        ("device", "thiết bị", "/dɪˈvaɪs/", "This device charges very fast."),
        ("software", "phần mềm", "/ˈsɒft.weər/", "Update the software regularly."),
        ("download", "tải xuống", "/ˌdaʊnˈləʊd/", "Download the app from the store."),
        ("password", "mật khẩu", "/ˈpɑːs.wɜːd/", "Choose a strong password."),
        ("screen", "màn hình", "/skriːn/", "The screen is cracked."),
        ("keyboard", "bàn phím", "/ˈkiː.bɔːd/", "I need a new keyboard."),
        ("battery", "pin", "/ˈbæt.ər.i/", "My battery is almost dead."),
        ("network", "mạng", "/ˈnet.wɜːk/", "The network is slow today."),
        ("upload", "tải lên", "/ʌpˈləʊd/", "Upload your photos here."),
        ("storage", "bộ nhớ lưu trữ", "/ˈstɔː.rɪdʒ/", "My phone is out of storage."),
        ("update", "cập nhật", "/ʌpˈdeɪt/", "A new update is available."),
        ("browser", "trình duyệt", "/ˈbraʊ.zər/", "Open the link in your browser."),
        ("artificial", "nhân tạo", "/ˌɑː.tɪˈfɪʃ.əl/", "Artificial intelligence is changing the world."),
        ("virus", "vi-rút", "/ˈvaɪə.rəs/", "My computer has a virus."),
        ("wireless", "không dây", "/ˈwaɪə.ləs/", "I use wireless headphones."),
    ]),
    "Emotions - Cảm xúc": ("Tính từ chỉ cảm xúc", [
        ("happy", "vui vẻ", "/ˈhæp.i/", "I'm happy to see you."),
        ("angry", "tức giận", "/ˈæŋ.ɡri/", "Why are you angry?"),
        ("nervous", "lo lắng, hồi hộp", "/ˈnɜː.vəs/", "I'm nervous about the exam."),
        ("proud", "tự hào", "/praʊd/", "My parents are proud of me."),
        ("jealous", "ghen tị", "/ˈdʒel.əs/", "He's jealous of his brother."),
        ("bored", "chán", "/bɔːd/", "I'm bored at home."),
        ("excited", "hào hứng", "/ɪkˈsaɪ.tɪd/", "The kids are excited about the trip."),
        ("embarrassed", "xấu hổ", "/ɪmˈbær.əst/", "I felt embarrassed after falling."),
        ("lonely", "cô đơn", "/ˈləʊn.li/", "She feels lonely in the city."),
        ("grateful", "biết ơn", "/ˈɡreɪt.fəl/", "I'm grateful for your help."),
        ("disappointed", "thất vọng", "/ˌdɪs.əˈpɔɪn.tɪd/", "He was disappointed with the result."),
        ("relaxed", "thư giãn", "/rɪˈlækst/", "I feel relaxed on holiday."),
        ("scared", "sợ hãi", "/skeəd/", "She is scared of the dark."),
    ]),
    "TOEIC Business": ("Từ thường gặp trong đề TOEIC", [
        ("invoice", "hóa đơn", "/ˈɪn.vɔɪs/", "Please send the invoice by email."),
        ("contract", "hợp đồng", "/ˈkɒn.trækt/", "Both sides signed the contract."),
        ("negotiate", "đàm phán", "/nəˈɡəʊ.ʃi.eɪt/", "We need to negotiate the price."),
        ("revenue", "doanh thu", "/ˈrev.ən.juː/", "Revenue rose by 10 percent."),
        ("budget", "ngân sách", "/ˈbʌdʒ.ɪt/", "We are over budget."),
        ("shipment", "lô hàng", "/ˈʃɪp.mənt/", "The shipment arrived late."),
        ("warehouse", "nhà kho", "/ˈweə.haʊs/", "The goods are stored in the warehouse."),
        ("supplier", "nhà cung cấp", "/səˈplaɪ.ər/", "We changed our supplier."),
        ("refund", "hoàn tiền", "/ˈriː.fʌnd/", "Can I get a refund?"),
        ("schedule", "lịch trình", "/ˈʃedʒ.uːl/", "The meeting is on schedule."),
        ("agenda", "chương trình nghị sự", "/əˈdʒen.də/", "What's on the agenda today?"),
        ("applicant", "người nộp đơn", "/ˈæp.lɪ.kənt/", "There were 50 applicants for the job."),
        ("merger", "sáp nhập", "/ˈmɜː.dʒər/", "The merger was announced yesterday."),
        ("expense", "chi phí", "/ɪkˈspens/", "Keep your travel expense receipts."),
        ("inventory", "hàng tồn kho", "/ˈɪn.vən.tər.i/", "We check inventory every month."),
        ("quarterly", "hàng quý", "/ˈkwɔː.təl.i/", "The quarterly report is ready."),
    ]),
    "Phrasal Verbs": ("Cụm động từ thông dụng", [
        ("give up", "từ bỏ", "/ɡɪv ʌp/", "Never give up on your dreams."),
        ("look after", "chăm sóc", "/lʊk ˈɑːf.tər/", "She looks after her little brother."),
        ("turn on", "bật", "/tɜːn ɒn/", "Turn on the light, please."),
        ("put off", "trì hoãn", "/pʊt ɒf/", "Don't put off your homework."),
        ("find out", "tìm ra", "/faɪnd aʊt/", "I need to find out the truth."),
        ("run out of", "hết, cạn", "/rʌn aʊt əv/", "We ran out of milk."),
        ("get along with", "hòa hợp với", "/ɡet əˈlɒŋ wɪð/", "I get along with my roommate."),
        ("take off", "cất cánh; cởi ra", "/teɪk ɒf/", "The plane took off on time."),
        ("look forward to", "mong đợi", "/lʊk ˈfɔː.wəd tə/", "I look forward to hearing from you."),
        ("come up with", "nghĩ ra", "/kʌm ʌp wɪð/", "She came up with a great idea."),
        ("carry on", "tiếp tục", "/ˈkær.i ɒn/", "Carry on with your work."),
        ("set up", "thành lập, cài đặt", "/set ʌp/", "They set up a new company."),
        ("break down", "hỏng, bị hỏng", "/breɪk daʊn/", "My car broke down on the way."),
        ("show up", "xuất hiện", "/ʃəʊ ʌp/", "He didn't show up at the party."),
    ]),
    "Sports - Thể thao": ("Từ vựng về thể thao", [
        ("football", "bóng đá", "/ˈfʊt.bɔːl/", "Football is popular in Vietnam."),
        ("swimming", "bơi lội", "/ˈswɪm.ɪŋ/", "Swimming is good exercise."),
        ("coach", "huấn luyện viên", "/kəʊtʃ/", "The coach is very strict."),
        ("referee", "trọng tài", "/ˌref.əˈriː/", "The referee blew the whistle."),
        ("stadium", "sân vận động", "/ˈsteɪ.di.əm/", "The stadium was full."),
        ("champion", "nhà vô địch", "/ˈtʃæm.pi.ən/", "She became the world champion."),
        ("score", "ghi bàn; tỉ số", "/skɔːr/", "What's the score?"),
        ("tournament", "giải đấu", "/ˈtʊə.nə.mənt/", "They won the tournament."),
        ("athlete", "vận động viên", "/ˈæθ.liːt/", "He is a professional athlete."),
        ("medal", "huy chương", "/ˈmed.əl/", "She won a gold medal."),
        ("opponent", "đối thủ", "/əˈpəʊ.nənt/", "Our opponent was very strong."),
        ("injury", "chấn thương", "/ˈɪn.dʒər.i/", "He missed the game due to injury."),
    ]),
}

# Xác suất chọn mỗi mức đánh giá: thẻ mới hay sai hơn thẻ đã thuộc
RATING_WEIGHTS_NEW = [0.30, 0.20, 0.40, 0.10]
RATING_WEIGHTS_KNOWN = [0.10, 0.15, 0.55, 0.20]
RATINGS = ["again", "hard", "good", "easy"]


def ascii_slug(text: str) -> str:
    text = text.replace("Đ", "D").replace("đ", "d")
    text = unicodedata.normalize("NFKD", text).encode("ascii", "ignore").decode()
    return "".join(c for c in text.lower() if c.isalnum())


def fake_email_filter():
    return User.email.like(f"%@{FAKE_DOMAIN}")


def delete_fake(db) -> int:
    # Các khóa ngoại đều ON DELETE CASCADE nên xóa user là xóa luôn deck, card, tiến độ, lịch sử.
    count = db.scalar(select(func.count()).select_from(User).where(fake_email_filter()))
    db.execute(delete(User).where(fake_email_filter()))
    return count or 0


def create_users_and_decks(db, rng: random.Random, n_users: int) -> list[tuple[User, list[Deck]]]:
    password_hash = hash_password(FAKE_PASSWORD)  # băm một lần, argon2 chậm
    result = []
    used_emails: set[str] = set()
    for i in range(1, n_users + 1):
        last, middle, first = rng.choice(LAST_NAMES), rng.choice(MIDDLE_NAMES), rng.choice(FIRST_NAMES)
        email = f"{ascii_slug(first)}.{ascii_slug(last)}{i}@{FAKE_DOMAIN}"
        used_emails.add(email)
        user = User(
            email=email,
            password_hash=password_hash,
            display_name=f"{last} {middle} {first}",
            timezone="Asia/Ho_Chi_Minh",
        )
        decks = []
        for title in rng.sample(list(THEMES), k=rng.randint(1, 4)):
            description, words = THEMES[title]
            picked = rng.sample(words, k=rng.randint(min(8, len(words)), len(words)))
            deck = Deck(
                title=title,
                description=description,
                is_public=rng.random() < 0.4,
                created_at=datetime.now(timezone.utc) - timedelta(days=rng.randint(0, 120)),
            )
            deck.cards = [
                Card(word=w, meaning=m, phonetic=p if rng.random() < 0.85 else None,
                     example=e if rng.random() < 0.7 else None)
                for w, m, p, e in picked
            ]
            user.decks.append(deck)
            decks.append(deck)
        db.add(user)
        result.append((user, decks))
    db.flush()  # lấy id cho user, deck, card
    return result


def simulate_study(db, rng: random.Random, users: list[tuple[User, list[Deck]]], days: int) -> tuple[int, int]:
    today = date.today()
    public_cards = [c.id for _, decks in users for d in decks if d.is_public for c in d.cards]
    progress_rows: list[dict] = []
    log_rows: list[dict] = []

    for user, decks in users:
        # Người dùng học thẻ của mình và đôi khi cả thẻ trong bộ công khai của người khác
        own = [c.id for d in decks for c in d.cards]
        own_set = set(own)
        others = [cid for cid in public_cards if cid not in own_set]
        borrowed = rng.sample(others, k=min(len(others), rng.choice([0, 0, 10, 20])))
        new_queue = own + borrowed
        rng.shuffle(new_queue)

        diligence = rng.uniform(0.15, 0.95)  # xác suất học trong một ngày
        new_per_day = rng.randint(3, 12)
        start = today - timedelta(days=rng.randint(days // 4, days))
        progress: dict[int, list] = {}  # card_id -> [repetitions, interval, ease, due]
        current = longest = 0
        last_day = None

        day = start
        while day <= today:
            if rng.random() < diligence:
                due = [cid for cid, p in progress.items() if p[3] <= day][:60]
                fresh = []
                while new_queue and len(fresh) < new_per_day:
                    fresh.append(new_queue.pop())
                for cid in due + fresh:
                    p = progress.setdefault(cid, [0, 0, 2.5, day])
                    weights = RATING_WEIGHTS_NEW if p[0] == 0 else RATING_WEIGHTS_KNOWN
                    rating = rng.choices(RATINGS, weights)[0]
                    reps, interval, ease = schedule(p[0], p[1], p[2], rating)
                    progress[cid] = [reps, interval, ease, day + timedelta(days=interval)]
                    log_rows.append({"user_id": user.id, "card_id": cid, "rating": rating, "reviewed_on": day})
                if due or fresh:
                    current, longest, last_day = updated_streak(current, longest, last_day, day)
            day += timedelta(days=1)

        user.current_streak, user.longest_streak, user.last_study_date = current, longest, last_day
        progress_rows += [
            {"user_id": user.id, "card_id": cid, "repetitions": r, "interval_days": i,
             "ease_factor": round(e, 2), "due_date": d}
            for cid, (r, i, e, d) in progress.items()
        ]

    if progress_rows:
        db.execute(insert(CardProgress), progress_rows)
    if log_rows:
        db.execute(insert(ReviewLog), log_rows)
    return len(progress_rows), len(log_rows)


def main() -> None:
    parser = argparse.ArgumentParser(description="Sinh dữ liệu giả cho LearnCard")
    parser.add_argument("--users", type=int, default=30, help="số người dùng giả (mặc định 30)")
    parser.add_argument("--days", type=int, default=60, help="số ngày lịch sử ôn tập (mặc định 60)")
    parser.add_argument("--seed", type=int, default=42, help="hạt giống ngẫu nhiên, cùng số thì ra cùng dữ liệu")
    parser.add_argument("--reset", action="store_true", help="xóa dữ liệu giả cũ trước khi sinh")
    parser.add_argument("--delete", action="store_true", help="chỉ xóa dữ liệu giả rồi thoát")
    args = parser.parse_args()

    rng = random.Random(args.seed)
    with SessionLocal() as db:
        if args.delete or args.reset:
            print(f"Đã xóa {delete_fake(db)} người dùng giả (kèm deck, thẻ, lịch sử).")
            if args.delete:
                db.commit()
                return
        elif db.scalar(select(func.count()).select_from(User).where(fake_email_filter())):
            print("Đã có dữ liệu giả. Chạy lại với --reset để xóa và sinh mới.")
            return

        users = create_users_and_decks(db, rng, args.users)
        n_progress, n_logs = simulate_study(db, rng, users, args.days)
        db.commit()

    n_decks = sum(len(d) for _, d in users)
    n_cards = sum(len(deck.cards) for _, d in users for deck in d)
    print(
        f"Đã tạo {len(users)} người dùng, {n_decks} bộ thẻ, {n_cards} thẻ, "
        f"{n_progress} dòng card_progress, {n_logs} lượt ôn (review_logs)."
    )
    print(f"Đăng nhập thử: {users[0][0].email} / {FAKE_PASSWORD}")


if __name__ == "__main__":
    main()
