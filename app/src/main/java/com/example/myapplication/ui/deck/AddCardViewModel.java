package com.example.myapplication.ui.deck;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.myapplication.R;
import com.example.myapplication.data.model.Dtos.CardIn;
import com.example.myapplication.ui.common.BaseViewModel;
import com.example.myapplication.ui.common.Event;
import com.example.myapplication.ui.common.FieldError;

/** Thêm / sửa một từ: kiểm tra dữ liệu và gọi POST hoặc PUT. */
public class AddCardViewModel extends BaseViewModel {

    public enum Field { WORD, MEANING }

    /** Kết quả lưu thành công: có đóng màn hình không. */
    public static class Saved {
        public final String word;
        public final boolean close;

        Saved(String word, boolean close) { this.word = word; this.close = close; }
    }

    private int deckId;
    private Integer cardId; // null = thêm mới
    private boolean initialized = false;
    private final MutableLiveData<String> deckTitle = new MutableLiveData<>();
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<Event<FieldError<Field>>> fieldError = new MutableLiveData<>();
    private final MutableLiveData<Event<Saved>> saved = new MutableLiveData<>();

    public AddCardViewModel(@NonNull Application app) { super(app); }

    /** Gọi trong onCreate; chỉ chạy lần đầu (không chạy lại khi xoay màn hình). */
    public void init(int deckId, @Nullable Integer cardId) {
        if (initialized) return;
        initialized = true;
        this.deckId = deckId;
        this.cardId = cardId;
        run(repo.deck(deckId), r -> { if (r.isSuccess()) deckTitle.setValue(r.data.title); });
    }

    public boolean isEdit() { return cardId != null; }
    public LiveData<String> getDeckTitle() { return deckTitle; }
    public LiveData<Boolean> getBusy() { return busy; }
    public LiveData<Event<FieldError<Field>>> getFieldError() { return fieldError; }
    public LiveData<Event<Saved>> getSaved() { return saved; }

    public void save(String word, String phonetic, String meaning, String example, boolean closeAfter) {
        if (word.isEmpty()) { error(Field.WORD); return; }
        if (meaning.isEmpty()) { error(Field.MEANING); return; }
        if (Boolean.TRUE.equals(busy.getValue())) return;

        busy.setValue(true);
        CardIn body = new CardIn(word, meaning, emptyToNull(phonetic), emptyToNull(example));
        run(repo.saveCard(deckId, cardId, body), r -> {
            busy.setValue(false);
            if (r.isSuccess()) saved.setValue(new Event<>(new Saved(word, closeAfter)));
            else toast(r.error);
        });
    }

    private void error(Field f) {
        fieldError.setValue(new Event<>(new FieldError<>(f, str(R.string.err_required))));
    }

    private static String emptyToNull(String s) { return s.isEmpty() ? null : s; }
}
