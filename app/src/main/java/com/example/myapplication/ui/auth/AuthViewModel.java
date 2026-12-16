package com.example.myapplication.ui.auth;

import android.app.Application;
import android.util.Patterns;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.myapplication.R;
import com.example.myapplication.ui.common.BaseViewModel;
import com.example.myapplication.ui.common.Event;
import com.example.myapplication.ui.common.FieldError;

/** Đăng nhập và đăng ký: kiểm tra dữ liệu nhập, gọi API, báo kết quả. */
public class AuthViewModel extends BaseViewModel {

    public enum Field { NAME, EMAIL, PASSWORD, CONFIRM }

    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<Event<FieldError<Field>>> fieldError = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> loggedIn = new MutableLiveData<>();

    public AuthViewModel(@NonNull Application app) { super(app); }

    public LiveData<Boolean> getLoading() { return loading; }
    public LiveData<Event<FieldError<Field>>> getFieldError() { return fieldError; }
    /** Phát khi đăng nhập/đăng ký thành công -> UI chuyển sang trang chủ. */
    public LiveData<Event<Boolean>> getLoggedIn() { return loggedIn; }

    public boolean hasSession() { return session.isLoggedIn(); }

    public void login(String email, String password) {
        if (email.isEmpty()) { error(Field.EMAIL, R.string.err_required); return; }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) { error(Field.EMAIL, R.string.err_email); return; }
        if (password.isEmpty()) { error(Field.PASSWORD, R.string.err_required); return; }

        loading.setValue(true);
        run(repo.login(email, password), r -> {
            loading.setValue(false);
            if (r.isSuccess()) loggedIn.setValue(new Event<>(true));
            else if (r.code == 401) error(Field.PASSWORD, r.error); // sai email hoặc mật khẩu
            else toast(r.error);
        });
    }

    public void register(String name, String email, String password, String confirm, boolean agreed) {
        if (name.isEmpty()) { error(Field.NAME, R.string.err_required); return; }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) { error(Field.EMAIL, R.string.err_email); return; }
        if (password.length() < 6) { error(Field.PASSWORD, R.string.err_password_len); return; }
        if (!password.equals(confirm)) { error(Field.CONFIRM, R.string.err_password_match); return; }
        if (!agreed) { toast(R.string.err_terms); return; }

        loading.setValue(true);
        run(repo.register(name, email, password), r -> {
            loading.setValue(false);
            if (r.isSuccess()) loggedIn.setValue(new Event<>(true));
            else if (r.code == 409) error(Field.EMAIL, r.error); // email đã được dùng
            else toast(r.error);
        });
    }

    private void error(Field f, int res) { error(f, str(res)); }

    private void error(Field f, String msg) { fieldError.setValue(new Event<>(new FieldError<>(f, msg))); }
}
