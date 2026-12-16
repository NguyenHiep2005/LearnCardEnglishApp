package com.example.myapplication.ui.quiz;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.myapplication.data.model.Dtos.CardOut;
import com.example.myapplication.ui.quiz.QuizGenerator.Question;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

public class QuizGeneratorTest {

    private static CardOut card(int id, String word, String meaning) {
        CardOut c = new CardOut();
        c.id = id;
        c.word = word;
        c.meaning = meaning;
        return c;
    }

    private static List<CardOut> deck(int n) {
        List<CardOut> cards = new ArrayList<>();
        for (int i = 0; i < n; i++) cards.add(card(i, "word" + i, "nghĩa " + i));
        return cards;
    }

    @Test
    public void tooFewCards_noQuiz() {
        assertFalse(QuizGenerator.canQuiz(deck(3)));
        assertTrue(QuizGenerator.build(deck(3), 10, new Random(1)).isEmpty());
        assertFalse(QuizGenerator.canQuiz(null));
    }

    @Test
    public void duplicateMeaningsDoNotCount() {
        List<CardOut> cards = Arrays.asList(
                card(1, "big", "to"), card(2, "large", "To "), card(3, "huge", "to"), card(4, "cat", "mèo"));
        // chỉ 2 nghĩa khác nhau nhưng 4 từ khác nhau -> vẫn hỏi được theo chiều nghĩa -> từ
        assertTrue(QuizGenerator.canQuiz(cards));
        for (Question q : QuizGenerator.build(cards, 10, new Random(7))) assertFalse(q.askMeaning);
    }

    @Test
    public void eachQuestionIsWellFormed() {
        for (long seed = 0; seed < 50; seed++) {
            List<CardOut> cards = deck(12);
            List<Question> qs = QuizGenerator.build(cards, 10, new Random(seed));
            assertEquals(10, qs.size());
            Set<Integer> seenCards = new HashSet<>();
            for (Question q : qs) {
                assertTrue("mỗi từ hỏi một lần", seenCards.add(q.card.id));
                assertEquals(QuizGenerator.OPTIONS, q.options.size());
                String expected = q.askMeaning ? q.card.meaning : q.card.word;
                assertEquals(expected, q.answer());
                Set<String> distinct = new HashSet<>();
                for (String o : q.options) distinct.add(o.toLowerCase(Locale.ROOT));
                assertEquals("lựa chọn không trùng nhau", q.options.size(), distinct.size());
            }
        }
    }

    @Test
    public void smallDeck_questionCountCappedByCards() {
        assertEquals(5, QuizGenerator.build(deck(5), 10, new Random(3)).size());
    }

    @Test
    public void correctAnswerPositionVaries() {
        Set<Integer> positions = new HashSet<>();
        for (Question q : QuizGenerator.build(deck(40), 40, new Random(11))) positions.add(q.correctIndex);
        assertEquals(4, positions.size());
    }
}
