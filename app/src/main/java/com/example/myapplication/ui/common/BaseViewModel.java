package com.example.myapplication.ui.common;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;

import com.example.myapplication.data.Repository;
import com.example.myapplication.data.Result;
import com.example.myapplication.data.SessionManager;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

// class cha cho các ViewModel, có sẵn Repository, SessionManager và toast
// xoay màn hình thì ViewModel không bị mất nên api đang gọi vẫn chạy tiếp
public abstract class BaseViewModel extends AndroidViewModel {

    protected final Repository repo;
    protected final SessionManager session;
    protected final MutableLiveData<Event<String>> message = new MutableLiveData<>();
    private final Map<LiveData<?>, Observer<?>> pending = new HashMap<>();

    protected BaseViewModel(@NonNull Application app) {
        super(app);
        repo = Repository.get(app);
        session = SessionManager.get(app);
    }

    // thông báo hiện ra bằng Toast
    public LiveData<Event<String>> getMessage() { return message; }

    protected void toast(String text) { message.setValue(new Event<>(text)); }
    protected void toast(@StringRes int res) { toast(getApplication().getString(res)); }
    protected String str(@StringRes int res, Object... args) { return getApplication().getString(res, args); }

    // gọi api rồi lấy kết quả cuối cùng (thành công hoặc lỗi) 1 lần
    // xong thì bỏ theo dõi luôn
    protected <T> void run(LiveData<Result<T>> source, Consumer<Result<T>> onDone) {
        Observer<Result<T>> observer = new Observer<Result<T>>() {
            @Override
            public void onChanged(Result<T> r) {
                if (r.isLoading()) return;
                source.removeObserver(this);
                pending.remove(source);
                onDone.accept(r);
            }
        };
        pending.put(source, observer);
        source.observeForever(observer);
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    protected void onCleared() {
        for (Map.Entry<LiveData<?>, Observer<?>> e : pending.entrySet()) {
            ((LiveData) e.getKey()).removeObserver((Observer) e.getValue());
        }
        pending.clear();
    }
}
