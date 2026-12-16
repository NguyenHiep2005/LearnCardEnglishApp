package com.example.myapplication.ui.study;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.myapplication.data.Scheduler;
import com.example.myapplication.data.model.Dtos.StudyCard;
import com.example.myapplication.ui.common.BaseViewModel;
import com.example.myapplication.ui.common.Event;

import java.util.ArrayList;
import java.util.List;

/**
 * Phiên ôn tập. Giữ hàng đợi thẻ, vị trí, số đếm; gửi đánh giá lên server.
 * Vì nằm trong ViewModel, xoay màn hình giữa phiên không làm mất tiến độ.
 */
public class StudyViewModel extends BaseViewModel {

    public static final String[] RATINGS = {"again", "hard", "good", "easy"};
    public static final int ALL_DUE = -1;

    public enum Phase { LOADING, CARD, DONE, EMPTY }

    /** Toàn bộ những gì màn hình cần để vẽ. */
    public static class State {
        public Phase phase = Phase.LOADING;
        public StudyCard card;
        public int position, total;   // position bắt đầu từ 0
        public boolean flipped, sending;
        public int[] intervals = new int[RATINGS.length]; // số ngày tới lần ôn sau cho từng nút
        public int reviewed, good, again;
    }

    private final MutableLiveData<State> state = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> fatal = new MutableLiveData<>();
    private final List<StudyCard> queue = new ArrayList<>();
    private int deckId = ALL_DUE;
    private int index, reviewed, good, again;
    private boolean flipped, sending;

    public StudyViewModel(@NonNull Application app) { super(app); }

    public LiveData<State> getState() { return state; }
    /** Lỗi tải phiên -> UI báo lỗi và đóng màn hình. */
    public LiveData<Event<String>> getFatal() { return fatal; }

    /** Chỉ tải ở lần đầu; khi xoay màn hình, phiên đang dở được giữ nguyên. */
    public void start(int deckId) {
        if (state.getValue() != null) return;
        this.deckId = deckId;
        restart();
    }

    public void restart() {
        queue.clear();
        index = reviewed = good = again = 0;
        flipped = sending = false;
        State s = new State();
        state.setValue(s);
        if (deckId == ALL_DUE) {
            run(repo.allDueCards(), r -> {
                if (r.isSuccess()) onLoaded(r.data);
                else fatal.setValue(new Event<>(r.error));
            });
        } else {
            run(repo.studySession(deckId), r -> {
                if (r.isSuccess()) onLoaded(r.data.cards);
                else fatal.setValue(new Event<>(r.error));
            });
        }
    }

    private void onLoaded(List<StudyCard> cards) {
        queue.addAll(cards);
        emit();
    }

    public void flip() {
        if (flipped || current() == null) return;
        flipped = true;
        emit();
    }

    public void rate(String rating) {
        StudyCard c = current();
        if (c == null || sending || !flipped) return;
        sending = true;
        emit();
        run(repo.review(c.id, rating), r -> {
            sending = false;
            if (r.isError()) {
                toast(r.error); // giữ nguyên thẻ để thử lại
                emit();
                return;
            }
            reviewed++;
            if (rating.equals("again")) {
                again++;
                // Quên -> gặp lại cuối phiên với tiến độ mới từ server
                c.repetitions = r.data.repetitions;
                c.intervalDays = r.data.intervalDays;
                c.easeFactor = r.data.easeFactor;
                queue.add(c);
            } else {
                good++;
            }
            index++;
            flipped = false;
            emit();
        });
    }

    private StudyCard current() {
        return index < queue.size() ? queue.get(index) : null;
    }

    private void emit() {
        State s = new State();
        s.total = queue.size();
        s.position = index;
        s.reviewed = reviewed;
        s.good = good;
        s.again = again;
        s.flipped = flipped;
        s.sending = sending;
        StudyCard c = current();
        if (c != null) {
            s.phase = Phase.CARD;
            s.card = c;
            for (int i = 0; i < RATINGS.length; i++) {
                s.intervals[i] = Scheduler.nextInterval(c.repetitions, c.intervalDays, c.easeFactor, RATINGS[i]);
            }
        } else {
            s.phase = reviewed == 0 ? Phase.EMPTY : Phase.DONE;
        }
        state.setValue(s);
    }
}
