package com.example.myapplication.ui.deck;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.myapplication.R;
import com.example.myapplication.data.model.CardStatus;
import com.example.myapplication.data.model.Dtos.CardOut;
import com.example.myapplication.data.model.Dtos.DeckOut;
import com.example.myapplication.data.model.Dtos.StudyCard;
import com.example.myapplication.data.model.Dtos.StudyOut;
import com.example.myapplication.ui.common.BaseViewModel;
import com.example.myapplication.ui.common.Event;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// chi tiết bộ thẻ: thông tin bộ, danh sách từ, sửa / xóa / sao chép
public class DeckDetailViewModel extends BaseViewModel {

    // danh sách từ kèm trạng thái học
    public static class CardsState {
        public final List<CardOut> cards;
        public final Map<Integer, CardStatus> status;

        CardsState(List<CardOut> cards, Map<Integer, CardStatus> status) {
            this.cards = cards;
            this.status = status;
        }
    }

    private int deckId = -1;
    private final MutableLiveData<DeckOut> deck = new MutableLiveData<>();
    private final MutableLiveData<CardsState> cards = new MutableLiveData<>();
    private final MutableLiveData<String> cardsError = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> close = new MutableLiveData<>();
    private final MutableLiveData<Event<Integer>> openDeck = new MutableLiveData<>();
    private List<CardOut> cardList;
    private StudyOut study;

    public DeckDetailViewModel(@NonNull Application app) { super(app); }

    public void init(int id) { deckId = id; }
    public int deckId() { return deckId; }

    public LiveData<DeckOut> getDeck() { return deck; }
    public LiveData<CardsState> getCards() { return cards; }
    // lỗi khi tải danh sách từ, null là không lỗi
    public LiveData<String> getCardsError() { return cardsError; }
    // đóng màn hình khi bộ bị xóa hoặc không có quyền xem
    public LiveData<Event<Boolean>> getClose() { return close; }
    // mở bộ thẻ vừa sao chép
    public LiveData<Event<Integer>> getOpenDeck() { return openDeck; }

    public boolean isOwner() { return deck.getValue() != null && deck.getValue().isOwner; }

    // gọi 3 api: thông tin bộ, danh sách từ và study để lấy trạng thái
    public void load() {
        run(repo.deck(deckId), r -> {
            if (r.isSuccess()) deck.setValue(r.data);
            else {
                toast(r.error);
                if (r.code == 404) close.setValue(new Event<>(true));
            }
        });
        run(repo.cards(deckId), r -> {
            if (r.isSuccess()) { cardList = r.data; cardsError.setValue(null); combine(); }
            // lỗi 404 xử lý ở trên rồi, tải lại bị lỗi thì giữ danh sách cũ
            else if (r.code != 404 && cardList == null) cardsError.setValue(r.error);
        });
        run(repo.study(deckId), r -> {
            if (r.isSuccess()) { study = r.data; combine(); }
        });
    }

    private void combine() {
        if (cardList == null) return;
        Map<Integer, CardStatus> status = new HashMap<>();
        if (study != null) {
            for (CardOut c : cardList) status.put(c.id, CardStatus.LEARNED);
            for (StudyCard s : study.cards) status.put(s.id, s.isNew ? CardStatus.NEW : CardStatus.DUE);
        }
        cards.setValue(new CardsState(cardList, status));
    }

    public void updateDeck(String title, String description, boolean isPublic) {
        run(repo.updateDeck(deckId, title, description, isPublic), r -> {
            if (r.isSuccess()) deck.setValue(r.data);
            else toast(r.error);
        });
    }

    public void deleteDeck() {
        run(repo.deleteDeck(deckId), r -> {
            if (r.isSuccess()) close.setValue(new Event<>(true));
            else toast(r.error);
        });
    }

    public void copyDeck() {
        run(repo.copyDeck(deckId), r -> {
            if (r.isSuccess()) {
                toast(R.string.copied);
                openDeck.setValue(new Event<>(r.data.id));
            } else {
                toast(r.error);
            }
        });
    }

    public void deleteCard(CardOut card) {
        run(repo.deleteCard(card.id), r -> {
            if (r.isSuccess()) load();
            else toast(r.error);
        });
    }
}
