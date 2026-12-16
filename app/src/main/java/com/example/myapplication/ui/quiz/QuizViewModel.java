package com.example.myapplication.ui.quiz;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.myapplication.R;
import com.example.myapplication.data.model.Dtos.CardOut;
import com.example.myapplication.ui.common.BaseViewModel;
import com.example.myapplication.ui.common.Event;
import com.example.myapplication.ui.quiz.QuizGenerator.Question;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Trắc nghiệm một bộ thẻ: tải từ, sinh câu hỏi, chấm điểm. Không gửi gì lên server. */
public class QuizViewModel extends BaseViewModel {

    public static final int QUESTIONS = 10;

    /** Ảnh chụp trạng thái để Activity vẽ lại (kể cả sau khi xoay màn hình). */
    public static final class State {
        public final boolean loading;
        public final Question question; // null khi đang tải hoặc đã xong
        public final int index, total, score;
        /** Lựa chọn của người dùng cho câu hiện tại, -1 nếu chưa chọn. */
        public final int selected;
        public final boolean finished;
        public final List<Question> wrong;

        State(boolean loading, Question question, int index, int total, int score,
              int selected, boolean finished, List<Question> wrong) {
            this.loading = loading;
            this.question = question;
            this.index = index;
            this.total = total;
            this.score = score;
            this.selected = selected;
            this.finished = finished;
            this.wrong = Collections.unmodifiableList(new ArrayList<>(wrong));
        }

        public boolean answered() { return selected >= 0; }
    }

    private final MutableLiveData<State> state = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> close = new MutableLiveData<>();
    private final Random rnd = new Random();
    private int deckId = -1;
    private List<CardOut> cards;
    private List<Question> questions = new ArrayList<>();
    private final List<Question> wrong = new ArrayList<>();
    private int index, score, selected = -1;

    public QuizViewModel(@NonNull Application app) { super(app); }

    public LiveData<State> getState() { return state; }
    /** Không làm được trắc nghiệm (lỗi tải / quá ít từ) -> đóng màn hình. */
    public LiveData<Event<Boolean>> getClose() { return close; }

    /** Gọi trong onCreate; chỉ tải lần đầu, xoay màn hình thì giữ nguyên bài đang làm. */
    public void start(int id) {
        if (deckId == id) return;
        deckId = id;
        state.setValue(new State(true, null, 0, 0, 0, -1, false, wrong));
        run(repo.cards(deckId), r -> {
            if (!r.isSuccess()) {
                toast(r.error);
                close.setValue(new Event<>(true));
                return;
            }
            cards = r.data;
            if (!QuizGenerator.canQuiz(cards)) {
                toast(str(R.string.quiz_need_cards, QuizGenerator.MIN_CARDS));
                close.setValue(new Event<>(true));
                return;
            }
            restart();
        });
    }

    public void restart() {
        questions = QuizGenerator.build(cards, QUESTIONS, rnd);
        wrong.clear();
        index = 0;
        score = 0;
        selected = -1;
        publish();
    }

    public void answer(int option) {
        if (selected >= 0 || index >= questions.size()) return;
        selected = option;
        Question q = questions.get(index);
        if (option == q.correctIndex) score++;
        else wrong.add(q);
        publish();
    }

    public void next() {
        if (selected < 0) return;
        index++;
        selected = -1;
        publish();
    }

    private void publish() {
        boolean finished = index >= questions.size();
        Question q = finished ? null : questions.get(index);
        state.setValue(new State(false, q, index, questions.size(), score, selected, finished, wrong));
    }
}
