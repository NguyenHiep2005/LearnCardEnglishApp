package com.example.myapplication.data;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.myapplication.R;
import com.example.myapplication.data.api.ApiClient;
import com.example.myapplication.data.api.ApiService;
import com.example.myapplication.data.model.Dtos.*;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Lớp duy nhất giao tiếp với API. Mỗi hàm trả về LiveData&lt;Result&lt;T&gt;&gt;:
 * phát LOADING trước, sau đó SUCCESS hoặc ERROR (kèm thông báo tiếng Việt).
 */
public final class Repository {

    private static Repository instance;
    private final ApiService api;
    private final SessionManager session;
    private final Context app;

    private Repository(Context ctx) {
        app = ctx.getApplicationContext();
        api = ApiClient.get(app);
        session = SessionManager.get(app);
    }

    public static synchronized Repository get(Context ctx) {
        if (instance == null) instance = new Repository(ctx);
        return instance;
    }

    // ---------- Auth ----------
    public LiveData<Result<TokenOut>> login(String email, String password) {
        return saveSession(api.login(new LoginIn(email, password)));
    }

    public LiveData<Result<TokenOut>> register(String name, String email, String password) {
        return saveSession(api.register(new RegisterIn(email, password, name, TimeZone.getDefault().getID())));
    }

    private LiveData<Result<TokenOut>> saveSession(Call<TokenOut> call) {
        MutableLiveData<Result<TokenOut>> live = new MutableLiveData<>(Result.loading());
        enqueue(call, r -> {
            if (r.isSuccess()) session.save(r.data);
            live.setValue(r);
        });
        return live;
    }

    public LiveData<Result<UserOut>> updateName(String name) {
        MutableLiveData<Result<UserOut>> live = new MutableLiveData<>(Result.loading());
        enqueue(api.updateMe(new UserUpdate(name)), r -> {
            if (r.isSuccess()) session.saveUser(r.data);
            live.setValue(r);
        });
        return live;
    }

    public LiveData<Result<Void>> changePassword(String oldPw, String newPw) {
        return call(api.changePassword(new ChangePasswordIn(oldPw, newPw)));
    }

    /** Gửi mã đặt lại mật khẩu tới email (server luôn trả 204, kể cả email chưa đăng ký). */
    public LiveData<Result<Void>> forgotPassword(String email) {
        return call(api.forgotPassword(new ForgotPasswordIn(email)));
    }

    /** Đặt mật khẩu mới bằng mã trong email; thành công thì lưu phiên đăng nhập luôn. */
    public LiveData<Result<TokenOut>> resetPassword(String email, String code, String newPassword) {
        return saveSession(api.resetPassword(new ResetPasswordIn(email, code, newPassword)));
    }

    // ---------- Bộ thẻ ----------
    /** scope: all | mine | public */
    public LiveData<Result<List<DeckOut>>> decks(String q, String scope) {
        return call(api.decks(q == null || q.isEmpty() ? null : q, scope));
    }
    public LiveData<Result<DeckOut>> deck(int id) { return call(api.deck(id)); }
    public LiveData<Result<DeckOut>> createDeck(String title, String desc, boolean isPublic) {
        return call(api.createDeck(new DeckIn(title, desc, isPublic)));
    }
    public LiveData<Result<DeckOut>> updateDeck(int id, String title, String desc, boolean isPublic) {
        return call(api.updateDeck(id, new DeckIn(title, desc, isPublic)));
    }
    public LiveData<Result<Void>> deleteDeck(int id) { return call(api.deleteDeck(id)); }
    public LiveData<Result<DeckOut>> copyDeck(int id) { return call(api.copyDeck(id)); }

    // ---------- Từ vựng ----------
    public LiveData<Result<List<CardOut>>> cards(int deckId) { return call(api.cards(deckId)); }
    public LiveData<Result<CardOut>> saveCard(int deckId, Integer cardId, CardIn body) {
        return call(cardId == null ? api.createCard(deckId, body) : api.updateCard(cardId, body));
    }
    public LiveData<Result<Void>> deleteCard(int cardId) { return call(api.deleteCard(cardId)); }

    // ---------- Học ----------
    /** Toàn bộ thẻ đến hạn + thẻ mới của một bộ (dùng cả để biết trạng thái từng thẻ). */
    public LiveData<Result<StudyOut>> study(int deckId) { return call(api.study(deckId, 200, 500)); }

    /** Phiên học một bộ: tối đa 20 thẻ mới như mặc định của backend. */
    public LiveData<Result<StudyOut>> studySession(int deckId) { return call(api.study(deckId, 20, 100)); }

    /**
     * Thẻ đến hạn của mọi bộ (backend chưa có endpoint gộp):
     * lấy danh sách bộ có due_count &gt; 0 rồi gọi /study cho từng bộ.
     */
    public LiveData<Result<List<StudyCard>>> allDueCards() {
        MutableLiveData<Result<List<StudyCard>>> live = new MutableLiveData<>(Result.loading());
        enqueue(api.decks(null, "all"), r -> {
            if (!r.isSuccess()) { live.setValue(Result.error(r.error, r.code)); return; }
            List<DeckOut> due = new ArrayList<>();
            for (DeckOut d : r.data) if (d.dueCount > 0) due.add(d);
            List<StudyCard> all = new ArrayList<>();
            if (due.isEmpty()) { live.setValue(Result.success(all)); return; }
            int[] pending = {due.size()};
            boolean[] failed = {false};
            for (DeckOut d : due) {
                enqueue(api.study(d.id, 0, 500), s -> {
                    if (failed[0]) return;
                    if (!s.isSuccess()) { failed[0] = true; live.setValue(Result.error(s.error, s.code)); return; }
                    all.addAll(s.data.cards);
                    if (--pending[0] == 0) live.setValue(Result.success(all));
                });
            }
        });
        return live;
    }

    public LiveData<Result<ReviewOut>> review(int cardId, String rating) {
        return call(api.review(cardId, new ReviewIn(rating)));
    }

    // ---------- Thống kê ----------
    public LiveData<Result<StatsOut>> stats() { return call(api.stats()); }

    // ---------- Tiện ích ----------
    private interface Done<T> { void on(Result<T> r); }

    private <T> LiveData<Result<T>> call(Call<T> call) {
        MutableLiveData<Result<T>> live = new MutableLiveData<>(Result.loading());
        enqueue(call, live::setValue);
        return live;
    }

    private <T> void enqueue(Call<T> call, Done<T> done) {
        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(@NonNull Call<T> c, @NonNull Response<T> res) {
                if (res.isSuccessful()) done.on(Result.success(res.body()));
                else done.on(Result.error(errorMessage(res), res.code()));
            }

            @Override
            public void onFailure(@NonNull Call<T> c, @NonNull Throwable t) {
                done.on(Result.error(app.getString(R.string.err_network), 0));
            }
        });
    }

    /** Đọc {"detail": "..."} hoặc {"detail": [{"msg": ...}]} (lỗi 422) từ FastAPI. */
    private String errorMessage(Response<?> res) {
        try (okhttp3.ResponseBody body = res.errorBody()) {
            if (body != null) {
                JsonObject obj = JsonParser.parseString(body.string()).getAsJsonObject();
                JsonElement detail = obj.get("detail");
                if (detail != null && detail.isJsonPrimitive()) return detail.getAsString();
                if (detail != null && detail.isJsonArray() && detail.getAsJsonArray().size() > 0) {
                    JsonObject first = detail.getAsJsonArray().get(0).getAsJsonObject();
                    return app.getString(R.string.err_invalid_data) + ": " + first.get("msg").getAsString();
                }
            }
        } catch (Exception ignored) {
            // rơi xuống thông báo chung
        }
        return app.getString(R.string.err_server, res.code());
    }
}
