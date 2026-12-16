package com.example.myapplication.reminder;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.example.myapplication.R;
import com.example.myapplication.data.SessionManager;
import com.example.myapplication.data.api.ApiClient;
import com.example.myapplication.data.model.Dtos.StatsOut;
import com.example.myapplication.ui.auth.LoginActivity;

import retrofit2.Response;

/**
 * Chạy mỗi ngày một lần (khoảng 20:00). Hỏi /stats để viết lời nhắc cụ thể;
 * nếu hôm nay đã ôn và không còn thẻ đến hạn thì không làm phiền.
 */
public class ReminderWorker extends Worker {

    private static final int NOTIFICATION_ID = 1001;

    public ReminderWorker(@NonNull Context ctx, @NonNull WorkerParameters params) {
        super(ctx, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context ctx = getApplicationContext();
        SessionManager session = SessionManager.get(ctx);
        if (!session.isLoggedIn() || !session.reminderOn()) return Result.success();
        if (!ReminderScheduler.hasPermission(ctx)) return Result.success();

        StatsOut stats = null;
        try {
            Response<StatsOut> res = ApiClient.get(ctx).stats().execute();
            if (res.isSuccessful()) stats = res.body();
        } catch (Exception ignored) {
            // Mất mạng / server tắt: vẫn nhắc bằng câu chung chung
        }
        if (!session.isLoggedIn()) return Result.success(); // token vừa hết hạn

        String text;
        if (stats == null) {
            text = ctx.getString(R.string.reminder_generic);
        } else if (stats.cardsDueToday > 0) {
            text = ctx.getString(R.string.reminder_due, stats.cardsDueToday);
        } else if (stats.reviewsToday > 0) {
            return Result.success(); // hôm nay đã học xong
        } else if (stats.currentStreak > 0) {
            text = ctx.getString(R.string.reminder_streak, stats.currentStreak);
        } else {
            text = ctx.getString(R.string.reminder_generic);
        }
        show(ctx, text);
        return Result.success();
    }

    @SuppressLint("MissingPermission") // đã kiểm tra bằng ReminderScheduler.hasPermission
    private static void show(Context ctx, String text) {
        ReminderScheduler.createChannel(ctx);
        Intent open = new Intent(ctx, LoginActivity.class) // tự chuyển sang màn hình chính nếu đã đăng nhập
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, ReminderScheduler.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(ContextCompat.getColor(ctx, R.color.violet))
                .setContentTitle(ctx.getString(R.string.reminder_title))
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true);
        NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID, b.build());
    }
}
