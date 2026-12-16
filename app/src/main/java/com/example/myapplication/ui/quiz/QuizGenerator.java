package com.example.myapplication.ui.quiz;

import com.example.myapplication.data.model.Dtos.CardOut;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Sinh câu hỏi trắc nghiệm 4 lựa chọn từ các từ của một bộ thẻ (chỉ chạy trên máy,
 * không ảnh hưởng lịch ôn). Mỗi câu ngẫu nhiên hỏi theo một trong hai chiều:
 * từ -> nghĩa, hoặc nghĩa -> từ. Đáp án nhiễu lấy từ các thẻ khác trong cùng bộ.
 */
public final class QuizGenerator {

    /** Cần ít nhất chừng này từ (đáp án khác nhau) mới có đủ 4 lựa chọn. */
    public static final int MIN_CARDS = 4;
    public static final int OPTIONS = 4;

    public static final class Question {
        public final CardOut card;
        /** true: hiện từ, chọn nghĩa; false: hiện nghĩa, chọn từ. */
        public final boolean askMeaning;
        public final List<String> options;
        public final int correctIndex;

        Question(CardOut card, boolean askMeaning, List<String> options, int correctIndex) {
            this.card = card;
            this.askMeaning = askMeaning;
            this.options = Collections.unmodifiableList(options);
            this.correctIndex = correctIndex;
        }

        public String prompt() { return askMeaning ? card.word : card.meaning; }
        public String answer() { return options.get(correctIndex); }
    }

    private QuizGenerator() {}

    /** Số đáp án khác nhau theo chiều hỏi (không phân biệt hoa thường, khoảng trắng). */
    static int distinct(List<CardOut> cards, boolean askMeaning) {
        Map<String, Boolean> seen = new LinkedHashMap<>();
        for (CardOut c : cards) seen.put(key(answerOf(c, askMeaning)), true);
        return seen.size();
    }

    /** Bộ thẻ có đủ từ để làm trắc nghiệm không. */
    public static boolean canQuiz(List<CardOut> cards) {
        return cards != null
                && (distinct(cards, true) >= MIN_CARDS || distinct(cards, false) >= MIN_CARDS);
    }

    /** Tối đa {@code max} câu, mỗi từ xuất hiện nhiều nhất một lần. */
    public static List<Question> build(List<CardOut> cards, int max, Random rnd) {
        List<Question> out = new ArrayList<>();
        if (!canQuiz(cards)) return out;
        boolean meaningOk = distinct(cards, true) >= MIN_CARDS;
        boolean wordOk = distinct(cards, false) >= MIN_CARDS;

        List<CardOut> order = new ArrayList<>(cards);
        Collections.shuffle(order, rnd);
        for (CardOut card : order) {
            if (out.size() >= max) break;
            boolean askMeaning = meaningOk && wordOk ? rnd.nextBoolean() : meaningOk;
            out.add(question(card, cards, askMeaning, rnd));
        }
        return out;
    }

    private static Question question(CardOut card, List<CardOut> all, boolean askMeaning, Random rnd) {
        String correct = answerOf(card, askMeaning);
        // Đáp án nhiễu: khác đáp án đúng và khác nhau đôi một
        Map<String, String> distractors = new LinkedHashMap<>();
        List<CardOut> pool = new ArrayList<>(all);
        Collections.shuffle(pool, rnd);
        for (CardOut c : pool) {
            if (distractors.size() >= OPTIONS - 1) break;
            String a = answerOf(c, askMeaning);
            String k = key(a);
            if (k.equals(key(correct)) || distractors.containsKey(k)) continue;
            distractors.put(k, a);
        }
        List<String> options = new ArrayList<>(distractors.values());
        int correctIndex = rnd.nextInt(options.size() + 1);
        options.add(correctIndex, correct);
        return new Question(card, askMeaning, options, correctIndex);
    }

    private static String answerOf(CardOut c, boolean askMeaning) {
        String s = askMeaning ? c.meaning : c.word;
        return s == null ? "" : s.trim();
    }

    private static String key(String s) {
        return s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
