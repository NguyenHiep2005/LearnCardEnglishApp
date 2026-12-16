package com.example.myapplication.ui.profile;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;

import com.example.myapplication.data.model.Accent;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.myapplication.R;
import com.example.myapplication.data.model.Dtos.StatsOut;
import com.example.myapplication.reminder.ReminderScheduler;
import com.example.myapplication.ui.common.BaseViewModel;
import com.example.myapplication.ui.common.Event;

/** Cá nhân: thông tin người dùng, số liệu tóm tắt, cài đặt, đổi tên/mật khẩu, đăng xuất. */
public class ProfileViewModel extends BaseViewModel {

    public static final int[] GOALS = {10, 20, 30, 50};

    private final MutableLiveData<String> name = new MutableLiveData<>();
    private final MutableLiveData<String> email = new MutableLiveData<>();
    private final MutableLiveData<StatsOut> stats = new MutableLiveData<>();
    private final MutableLiveData<Integer> dailyGoal = new MutableLiveData<>();
    private final MutableLiveData<Accent> accent = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> passwordChanged = new MutableLiveData<>();
    private final MutableLiveData<Event<String>> passwordError = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> loggedOut = new MutableLiveData<>();

    public ProfileViewModel(@NonNull Application app) {
        super(app);
        name.setValue(session.userName());
        email.setValue(session.userEmail());
        dailyGoal.setValue(session.dailyGoal());
        accent.setValue(session.accent());
    }

    public LiveData<String> getName() { return name; }
    public LiveData<String> getEmail() { return email; }
    public LiveData<StatsOut> getStats() { return stats; }
    public LiveData<Integer> getDailyGoal() { return dailyGoal; }
    public LiveData<Accent> getAccent() { return accent; }

    public void setAccent(Accent a) {
        session.setAccent(a);
        accent.setValue(a);
    }
    public LiveData<Event<Boolean>> getPasswordChanged() { return passwordChanged; }
    public LiveData<Event<String>> getPasswordError() { return passwordError; }
    public LiveData<Event<Boolean>> getLoggedOut() { return loggedOut; }

    public void load() {
        run(repo.stats(), r -> { if (r.isSuccess()) stats.setValue(r.data); });
    }

    // Mục tiêu và nhắc học: backend chưa có nên lưu trên máy
    public void setDailyGoal(int goal) {
        session.setDailyGoal(goal);
        dailyGoal.setValue(goal);
    }

    public boolean reminderOn() { return session.reminderOn(); }
    public void setReminder(boolean on) {
        session.setReminder(on);
        ReminderScheduler.sync(getApplication());
    }

    /** Bật/tắt chế độ tối: lưu lại rồi áp dụng cho toàn app (các màn hình tự vẽ lại). */
    public void setDarkMode(boolean on) {
        int mode = on ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO;
        session.setNightMode(mode);
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    /** PUT /auth/me */
    public void updateName(String newName) {
        if (newName.isEmpty()) return;
        run(repo.updateName(newName), r -> {
            if (r.isSuccess()) name.setValue(r.data.displayName);
            else toast(r.error);
        });
    }

    /** POST /auth/change-password */
    public void changePassword(String oldPw, String newPw) {
        if (newPw.length() < 6) {
            passwordError.setValue(new Event<>(str(R.string.err_password_len)));
            return;
        }
        run(repo.changePassword(oldPw, newPw), r -> {
            if (r.isSuccess()) {
                toast(R.string.password_changed);
                passwordChanged.setValue(new Event<>(true));
            } else {
                passwordError.setValue(new Event<>(r.error));
            }
        });
    }

    public void logout() {
        session.clear();
        ReminderScheduler.cancel(getApplication());
        loggedOut.setValue(new Event<>(true));
    }
}
