package com.example.myapplication.ui.home;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.myapplication.data.model.Dtos.CardOut;
import com.example.myapplication.data.model.Dtos.DeckOut;
import com.example.myapplication.data.model.Dtos.StatsOut;
import com.example.myapplication.ui.common.BaseViewModel;

import java.util.Calendar;
import java.util.List;

// trang chủ: lấy stats với danh sách bộ thẻ, chọn việc cho nút chính
public class HomeViewModel extends BaseViewModel {

    // nút chính: ôn thẻ đến hạn, học từ mới hoặc không có gì
    public enum Action { REVIEW_ALL, LEARN_NEW, NONE }

    public static class HomeState {
        public int streak, due, reviewedToday, newCards, learned;
        public Action action;
        public int actionDeckId;
        public String actionDeckTitle;

        public int goal() { return due + reviewedToday; }
    }

    private final MutableLiveData<HomeState> state = new MutableLiveData<>();
    private final MutableLiveData<List<DeckOut>> decks = new MutableLiveData<>();
    private final MutableLiveData<CardOut> wordOfDay = new MutableLiveData<>();
    private StatsOut stats;

    public HomeViewModel(@NonNull Application app) { super(app); }

    public LiveData<HomeState> getState() { return state; }
    public LiveData<List<DeckOut>> getDecks() { return decks; }
    // null là không có từ để hiện
    public LiveData<CardOut> getWordOfDay() { return wordOfDay; }
    public String userName() { return session.userName(); }

    // mỗi lần vào lại màn hình thì gọi để cập nhật số liệu
    public void load() {
        run(repo.stats(), r -> {
            if (r.isSuccess()) { stats = r.data; combine(); }
            else toast(r.error);
        });
        run(repo.decks(null, "all"), r -> {
            if (!r.isSuccess()) return;
            decks.setValue(r.data);
            combine();
            loadWordOfDay(r.data);
        });
    }

    private void combine() {
        List<DeckOut> list = decks.getValue();
        if (stats == null || list == null) return;
        HomeState s = new HomeState();
        s.streak = stats.currentStreak;
        s.due = stats.cardsDueToday;
        s.reviewedToday = stats.reviewsToday;
        s.learned = stats.cardsLearned;
        DeckOut deckWithNew = null;
        for (DeckOut d : list) {
            s.newCards += d.newCount;
            if (deckWithNew == null && d.isOwner && d.newCount > 0) deckWithNew = d;
        }
        if (s.due > 0) {
            s.action = Action.REVIEW_ALL;
        } else if (deckWithNew != null) {
            s.action = Action.LEARN_NEW;
            s.actionDeckId = deckWithNew.id;
            s.actionDeckTitle = deckWithNew.title;
        } else {
            s.action = Action.NONE;
        }
        state.setValue(s);
    }

    // từ của ngày: lấy theo ngày trong năm
    private void loadWordOfDay(List<DeckOut> list) {
        DeckOut source = null;
        for (DeckOut d : list) if (d.cardCount > 0) { source = d; break; }
        if (source == null) { wordOfDay.setValue(null); return; }
        run(repo.cards(source.id), r -> {
            if (!r.isSuccess() || r.data.isEmpty()) { wordOfDay.setValue(null); return; }
            int day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
            wordOfDay.setValue(r.data.get(day % r.data.size()));
        });
    }
}
