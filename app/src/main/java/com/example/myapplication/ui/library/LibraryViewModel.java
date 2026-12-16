package com.example.myapplication.ui.library;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.myapplication.data.Result;
import com.example.myapplication.data.model.Dtos.DeckOut;
import com.example.myapplication.ui.common.BaseViewModel;
import com.example.myapplication.ui.common.Event;

import java.util.List;

/** Thư viện: tìm kiếm (có debounce), lọc theo phạm vi, tạo bộ thẻ. */
public class LibraryViewModel extends BaseViewModel {

    private static final long DEBOUNCE_MS = 300;

    private final MutableLiveData<Result<List<DeckOut>>> decks = new MutableLiveData<>();
    private final MutableLiveData<Event<Integer>> openDeck = new MutableLiveData<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refreshTask = this::refresh;
    private String query = "";
    private String scope = "all";
    private int requestId = 0;

    public LibraryViewModel(@NonNull Application app) { super(app); }

    /** Danh sách bộ thẻ kèm trạng thái tải / lỗi. */
    public LiveData<Result<List<DeckOut>>> getDecks() { return decks; }
    /** Phát id bộ vừa tạo để UI mở màn chi tiết. */
    public LiveData<Event<Integer>> getOpenDeck() { return openDeck; }

    public boolean hasQuery() { return query != null && !query.isEmpty(); }
    public String scope() { return scope; }

    /** Gõ tìm kiếm: đợi 300 ms sau phím cuối rồi mới gọi API. */
    public void setQuery(String q) {
        if (q.equals(query)) return;
        query = q;
        handler.removeCallbacks(refreshTask);
        handler.postDelayed(refreshTask, DEBOUNCE_MS);
    }

    /** scope: all | mine | public */
    public void setScope(String s) {
        if (s.equals(scope)) return;
        scope = s;
        refresh();
    }

    /** GET /decks?q=&scope= ; bỏ qua kết quả của lần tìm cũ nếu đã có lần mới hơn. */
    public void refresh() {
        handler.removeCallbacks(refreshTask);
        int id = ++requestId;
        if (decks.getValue() == null || !decks.getValue().isSuccess()) decks.setValue(Result.loading());
        run(repo.decks(query, scope), r -> {
            if (id == requestId) decks.setValue(r);
        });
    }

    public void createDeck(String title, String description, boolean isPublic) {
        run(repo.createDeck(title, description, isPublic), r -> {
            if (r.isSuccess()) openDeck.setValue(new Event<>(r.data.id));
            else toast(r.error);
        });
    }

    @Override
    protected void onCleared() {
        handler.removeCallbacks(refreshTask);
        super.onCleared();
    }
}
