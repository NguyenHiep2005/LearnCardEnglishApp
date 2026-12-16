package com.example.myapplication.ui.auth;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.util.Patterns;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.myapplication.R;
import com.example.myapplication.ui.common.BaseViewModel;
import com.example.myapplication.ui.common.Event;
import com.example.myapplication.ui.common.FieldError;

/**
 * Quên mật khẩu, 2 bước:
 * 1. nhập email -> POST /auth/forgot-password (server gửi mã 6 số);
 * 2. nhập mã + mật khẩu mới -> POST /auth/reset-password (thành công thì đăng nhập luôn).
 */
public class ForgotPasswordViewModel extends BaseViewModel {

    public enum Step { EMAIL, CODE }
    public enum Field { EMAIL, CODE, PASSWORD, CONFIRM }

    /** Khớp với RESET_CODE_RESEND_SECONDS của backend. */
    private static final int RESEND_SECONDS = 60;

    private final MutableLiveData<Step> step = new MutableLiveData<>(Step.EMAIL);
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> resendIn = new MutableLiveData<>(0);
    private final MutableLiveData<Event<FieldError<Field>>> fieldError = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> loggedIn = new MutableLiveData<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            Integer s = resendIn.getValue();
            if (s == null || s <= 0) return;
            resendIn.setValue(s - 1);
            handler.postDelayed(this, 1000);
        }
    };
    private String email = "";

    public ForgotPasswordViewModel(@NonNull Application app) { super(app); }

    public LiveData<Step> getStep() { return step; }
    public LiveData<Boolean> getLoading() { return loading; }
    /** Số giây còn phải chờ trước khi được gửi lại mã (0 = gửi được). */
    public LiveData<Integer> getResendIn() { return resendIn; }
    public LiveData<Event<FieldError<Field>>> getFieldError() { return fieldError; }
    public LiveData<Event<Boolean>> getLoggedIn() { return loggedIn; }
    public String email() { return email; }

    public void sendCode(String input) {
        String e = input.trim();
        if (e.isEmpty()) { error(Field.EMAIL, str(R.string.err_required)); return; }
        if (!Patterns.EMAIL_ADDRESS.matcher(e).matches()) { error(Field.EMAIL, str(R.string.err_email)); return; }
        email = e;
        request();
    }

    public void resend() {
        Integer s = resendIn.getValue();
        if (s != null && s > 0) return;
        request();
    }

    private void request() {
        loading.setValue(true);
        run(repo.forgotPassword(email), r -> {
            loading.setValue(false);
            if (!r.isSuccess()) { toast(r.error); return; }
            toast(R.string.code_sent);
            step.setValue(Step.CODE);
            startCountdown();
        });
    }

    public void backToEmail() { step.setValue(Step.EMAIL); }

    public void reset(String code, String password, String confirm) {
        String c = code.trim();
        if (!c.matches("\\d{6}")) { error(Field.CODE, str(R.string.err_code)); return; }
        if (password.length() < 6) { error(Field.PASSWORD, str(R.string.err_password_len)); return; }
        if (!password.equals(confirm)) { error(Field.CONFIRM, str(R.string.err_password_match)); return; }

        loading.setValue(true);
        run(repo.resetPassword(email, c, password), r -> {
            loading.setValue(false);
            if (r.isSuccess()) {
                toast(R.string.password_reset_done);
                loggedIn.setValue(new Event<>(true));
            } else if (r.code == 400) {
                error(Field.CODE, r.error); // mã sai / hết hạn / sai quá nhiều lần
            } else {
                toast(r.error);
            }
        });
    }

    private void startCountdown() {
        handler.removeCallbacks(tick);
        resendIn.setValue(RESEND_SECONDS);
        handler.postDelayed(tick, 1000);
    }

    private void error(Field f, String msg) { fieldError.setValue(new Event<>(new FieldError<>(f, msg))); }

    @Override
    protected void onCleared() {
        super.onCleared();
        handler.removeCallbacks(tick);
    }
}
