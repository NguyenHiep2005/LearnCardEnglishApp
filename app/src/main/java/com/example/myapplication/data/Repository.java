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

// class này dùng để gọi api
// hàm nào cũng trả về LiveData: đầu tiên là LOADING, sau đó là SUCCESS hoặc ERROR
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

    // ===== đăng nhập / đăng ký =====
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

    // gửi mã đổi mật khẩu về email (email chưa đăng ký server cũng trả về ok)
    public LiveData<Result<Void>> forgotPassword(String email) {
        return call(api.forgotPassword(new ForgotPasswordIn(email)));
    }

    // đặt lại mật khẩu bằng mã trong email, xong thì lưu đăng nhập luôn
    public LiveData<Result<TokenOut>> resetPassword(String email, String code, String newPassword) {
        return saveSession(api.resetPassword(new ResetPasswordIn(email, code, newPassword)));
    }

    // ===== bộ thẻ =====
    // scope có 3 loại: all, mine, public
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

    // ===== từ vựng =====
    public LiveData<Result<List<CardOut>>> cards(int deckId) { return call(api.cards(deckId)); }
    public LiveData<Result<CardOut>> saveCard(int deckId, Integer cardId, CardIn body) {
        return call(cardId == null ? api.createCard(deckId, body) : api.updateCard(cardId, body));
    }
    public LiveData<Result<Void>> deleteCard(int cardId) { return call(api.deleteCard(cardId)); }

    // ===== học =====
    // lấy thẻ đến hạn và thẻ mới của 1 bộ
    public LiveData<Result<StudyOut>> study(int deckId) { return call(api.study(deckId, 200, 500)); }

    // lấy thẻ để học, tối đa 20 thẻ mới
    public LiveData<Result<StudyOut>> studySession(int deckId) { return call(api.study(deckId, 20, 100)); }

    // lấy thẻ đến hạn của tất cả các bộ
    // backend chưa có api này nên phải lấy từng bộ có due_count > 0 rồi gọi study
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

    // ===== thống kê =====
    public LiveData<Result<StatsOut>> stats() { return call(api.stats()); }

    // ===== hàm phụ =====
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

    // lấy câu báo lỗi trong "detail" mà FastAPI trả về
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
            // không đọc được thì dùng câu báo lỗi chung
        }
        return app.getString(R.string.err_server, res.code());
    }
}
