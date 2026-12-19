package com.example.myapplication.reminder;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.content.ContextCompat;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.example.myapplication.R;
import com.example.myapplication.data.SessionManager;

import java.util.Calendar;
import java.util.concurrent.TimeUnit;

// đặt / hủy nhắc học mỗi ngày bằng WorkManager
public final class ReminderScheduler {

    static final String CHANNEL_ID = "daily_reminder";
    private static final String WORK_NAME = "daily_reminder";
    // giờ nhắc mặc định
    public static final int HOUR = 20;

    private ReminderScheduler() {}

    // đã đăng nhập và đang bật nhắc thì đặt lịch, không thì hủy
    public static void sync(Context ctx) {
        SessionManager s = SessionManager.get(ctx);
        if (s.isLoggedIn() && s.reminderOn()) schedule(ctx);
        else cancel(ctx);
    }

    private static void schedule(Context ctx) {
        createChannel(ctx);
        // không cần mạng, không gọi được api thì vẫn nhắc bình thường
        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(ReminderWorker.class, 1, TimeUnit.DAYS)
                .setInitialDelay(delayUntilNext(HOUR), TimeUnit.MILLISECONDS)
                .setConstraints(new Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.NOT_REQUIRED).build())
                .build();
        // dùng KEEP để mở app nhiều lần không bị đặt lại giờ
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req);
    }

    public static void cancel(Context ctx) {
        WorkManager.getInstance(ctx).cancelUniqueWork(WORK_NAME);
    }

    // tính số mili giây từ bây giờ tới giờ nhắc tiếp theo
    static long delayUntilNext(int hour) {
        Calendar now = Calendar.getInstance();
        Calendar next = (Calendar) now.clone();
        next.set(Calendar.HOUR_OF_DAY, hour);
        next.set(Calendar.MINUTE, 0);
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (!next.after(now)) next.add(Calendar.DAY_OF_MONTH, 1);
        return next.getTimeInMillis() - now.getTimeInMillis();
    }

    // android 13 trở lên phải xin quyền thông báo, máy cũ thì không cần
    public static boolean hasPermission(Context ctx) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    static void createChannel(Context ctx) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL_ID,
                ctx.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT);
        ctx.getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }
}
