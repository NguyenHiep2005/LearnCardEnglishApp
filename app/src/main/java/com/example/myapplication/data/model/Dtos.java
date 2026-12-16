package com.example.myapplication.data.model;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Dữ liệu vào/ra của API, khớp với backend/app/schemas.py. */
public final class Dtos {
    private Dtos() {}

    // ---------- Auth ----------
    public static class LoginIn {
        public String email, password;
        public LoginIn(String email, String password) { this.email = email; this.password = password; }
    }

    public static class RegisterIn {
        public String email, password;
        @SerializedName("display_name") public String displayName;
        public String timezone;
        public RegisterIn(String email, String password, String displayName, String timezone) {
            this.email = email; this.password = password; this.displayName = displayName; this.timezone = timezone;
        }
    }

    public static class UserOut {
        public int id;
        public String email;
        @SerializedName("display_name") public String displayName;
        public String timezone;
    }

    public static class TokenOut {
        @SerializedName("access_token") public String accessToken;
        public UserOut user;
    }

    public static class UserUpdate {
        @SerializedName("display_name") public String displayName;
        public UserUpdate(String displayName) { this.displayName = displayName; }
    }

    public static class ChangePasswordIn {
        @SerializedName("old_password") public String oldPassword;
        @SerializedName("new_password") public String newPassword;
        public ChangePasswordIn(String oldPassword, String newPassword) {
            this.oldPassword = oldPassword; this.newPassword = newPassword;
        }
    }

    public static class ForgotPasswordIn {
        public String email;
        public ForgotPasswordIn(String email) { this.email = email; }
    }

    public static class ResetPasswordIn {
        public String email, code;
        @SerializedName("new_password") public String newPassword;
        public ResetPasswordIn(String email, String code, String newPassword) {
            this.email = email; this.code = code; this.newPassword = newPassword;
        }
    }

    // ---------- Bộ thẻ ----------
    public static class DeckIn {
        public String title, description;
        @SerializedName("is_public") public boolean isPublic;
        public DeckIn(String title, String description, boolean isPublic) {
            this.title = title; this.description = description; this.isPublic = isPublic;
        }
    }

    public static class DeckOut {
        public int id;
        @SerializedName("owner_id") public int ownerId;
        @SerializedName("owner_name") public String ownerName;
        public String title, description;
        @SerializedName("is_public") public boolean isPublic;
        @SerializedName("is_owner") public boolean isOwner;
        @SerializedName("card_count") public int cardCount;
        @SerializedName("due_count") public int dueCount;
        @SerializedName("new_count") public int newCount;

        /** Số thẻ đã học ít nhất một lần. */
        public int learned() { return cardCount - newCount; }

        /** % thẻ đã học, 0–100. */
        public int progress() { return cardCount == 0 ? 0 : learned() * 100 / cardCount; }

        public String initial() {
            return title == null || title.isEmpty() ? "?" : title.substring(0, 1).toUpperCase();
        }
    }

    // ---------- Từ vựng ----------
    public static class CardIn {
        public String word, meaning, phonetic, example;
        public CardIn(String word, String meaning, String phonetic, String example) {
            this.word = word; this.meaning = meaning; this.phonetic = phonetic; this.example = example;
        }
    }

    public static class CardOut {
        public int id;
        @SerializedName("deck_id") public int deckId;
        public String word, meaning, phonetic, example;
    }

    // ---------- Học ----------
    public static class StudyCard extends CardOut {
        @SerializedName("is_new") public boolean isNew;
        public int repetitions;
        @SerializedName("interval_days") public int intervalDays;
        @SerializedName("ease_factor") public double easeFactor;
        @SerializedName("due_date") public String dueDate;
    }

    public static class StudyOut {
        @SerializedName("deck_id") public int deckId;
        @SerializedName("deck_title") public String deckTitle;
        @SerializedName("due_count") public int dueCount;
        @SerializedName("new_count") public int newCount;
        public List<StudyCard> cards;
    }

    public static class ReviewIn {
        public String rating;
        public ReviewIn(String rating) { this.rating = rating; }
    }

    public static class ReviewOut {
        @SerializedName("card_id") public int cardId;
        public String rating;
        public int repetitions;
        @SerializedName("interval_days") public int intervalDays;
        @SerializedName("ease_factor") public double easeFactor;
        @SerializedName("due_date") public String dueDate;
        @SerializedName("current_streak") public int currentStreak;
        @SerializedName("longest_streak") public int longestStreak;
    }

    // ---------- Thống kê ----------
    public static class DailyCount {
        public String date; // yyyy-MM-dd
        public int count;
    }

    public static class StatsOut {
        public String today;
        @SerializedName("current_streak") public int currentStreak;
        @SerializedName("longest_streak") public int longestStreak;
        @SerializedName("reviews_today") public int reviewsToday;
        @SerializedName("total_reviews") public int totalReviews;
        @SerializedName("retention_rate") public Double retentionRate; // null nếu chưa ôn
        @SerializedName("cards_learned") public int cardsLearned;
        @SerializedName("cards_due_today") public int cardsDueToday;
        @SerializedName("deck_count") public int deckCount;
        @SerializedName("last_7_days") public List<DailyCount> last7Days;
    }
}
