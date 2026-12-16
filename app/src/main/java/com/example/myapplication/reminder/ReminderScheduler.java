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

/** Đặt / hủy lịch nhắc học hằng ngày bằng WorkManager. */
public final class ReminderScheduler {

    static final String CHANNEL_ID = "daily_reminder";
    private static final String WORK_NAME = "daily_reminder";
    /** Giờ nhắc mặc định (theo giờ máy). */
    public static final int HOUR = 20;

    private ReminderScheduler() {}

    /** Bật nhắc nếu đã đăng nhập và người dùng chưa tắt; ngược lại hủy. Gọi được nhiều lần. */
    public static void sync(Context ctx) {
        SessionManager s = SessionManager.get(ctx);
        if (s.isLoggedIn() && s.reminderOn()) schedule(ctx);
        else cancel(ctx);
    }

    private static void schedule(Context ctx) {
        createChannel(ctx);
        // Mạng không bắt buộc: không gọi được /stats thì vẫn nhắc bằng câu chung chung.
        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(ReminderWorker.class, 1, TimeUnit.DAYS)
                .setInitialDelay(delayUntilNext(HOUR), TimeUnit.MILLISECONDS)
                .setConstraints(new Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.NOT_REQUIRED).build())
                .build();
        // KEEP: mở app nhiều lần không làm lệch giờ nhắc đã đặt.
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req);
    }

    public static void cancel(Context ctx) {
        WorkManager.getInstance(ctx).cancelUniqueWork(WORK_NAME);
    }

    /** Số mili giây từ bây giờ đến lần kế tiếp đồng hồ chỉ hour:00. */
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

    /** Android 13+ cần quyền POST_NOTIFICATIONS; bản cũ hơn luôn được phép. */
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
