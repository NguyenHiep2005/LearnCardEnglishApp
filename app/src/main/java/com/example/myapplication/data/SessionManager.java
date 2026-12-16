package com.example.myapplication.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.myapplication.data.model.Accent;
import com.example.myapplication.data.model.Dtos;

/** Lưu JWT, thông tin người dùng và cài đặt cục bộ trong SharedPreferences. */
public final class SessionManager {

    private static final String PREFS = "learncard_session";
    private static SessionManager instance;
    private final SharedPreferences prefs;

    private SessionManager(Context ctx) {
        prefs = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized SessionManager get(Context ctx) {
        if (instance == null) instance = new SessionManager(ctx);
        return instance;
    }

    public void save(Dtos.TokenOut token) {
        prefs.edit().putString("token", token.accessToken).apply();
        saveUser(token.user);
    }

    public void saveUser(Dtos.UserOut user) {
        prefs.edit()
                .putInt("user_id", user.id)
                .putString("email", user.email)
                .putString("name", user.displayName)
                .apply();
    }

    public String token() { return prefs.getString("token", null); }
    public boolean isLoggedIn() { return token() != null; }
    public String userName() { return prefs.getString("name", ""); }
    public String userEmail() { return prefs.getString("email", ""); }

    public void clear() {
        prefs.edit().remove("token").remove("user_id").remove("email").remove("name").apply();
    }

    // Cài đặt chỉ lưu trên máy (backend chưa có)
    public int dailyGoal() { return prefs.getInt("daily_goal", 20); }
    public void setDailyGoal(int n) { prefs.edit().putInt("daily_goal", n).apply(); }
    public boolean reminderOn() { return prefs.getBoolean("reminder", true); }
    public void setReminder(boolean on) { prefs.edit().putBoolean("reminder", on).apply(); }

    /** Giọng phát âm tiếng Anh (US/UK). */
    public Accent accent() { return Accent.from(prefs.getString("accent", Accent.US.name())); }
    public void setAccent(Accent a) { prefs.edit().putString("accent", a.name()).apply(); }

    /** Chế độ sáng/tối: giá trị của AppCompatDelegate.MODE_NIGHT_* (mặc định: theo hệ thống). */
    public int nightMode() { return prefs.getInt("night_mode", -1); }
    public void setNightMode(int mode) { prefs.edit().putInt("night_mode", mode).apply(); }
}
