package com.example.myapplication.ui.common;

import android.app.Activity;
import android.content.res.Configuration;
import android.content.Context;
import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

// các hàm hỗ trợ giao diện tràn viền (android 15 bắt buộc)
public final class UiUtils {
    private UiUtils() {}

    // thêm padding cho view để không bị thanh trạng thái / thanh điều hướng che
    // trái phải cũng cộng vào vì xoay ngang thì tai thỏ nằm bên cạnh
    public static void applyInsets(View view, boolean top, boolean bottom) {
        applyInsets(view, top, bottom, true);
    }

    // giống hàm trên nhưng có thể không cộng trái phải
    public static void applyInsets(View view, boolean top, boolean bottom, boolean sides) {
        final int l = view.getPaddingLeft(), t = view.getPaddingTop(),
                r = view.getPaddingRight(), b = view.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout()
                    | WindowInsetsCompat.Type.ime());
            v.setPadding(l + (sides ? bars.left : 0), t + (top ? bars.top : 0),
                    r + (sides ? bars.right : 0), b + (bottom ? bars.bottom : 0));
            return insets;
        });
        ViewCompat.requestApplyInsets(view);
    }

    // true thì icon thanh trạng thái màu tối
    public static void lightStatusBar(Activity activity, boolean light) {
        WindowCompat.getInsetsController(activity.getWindow(), activity.getWindow().getDecorView())
                .setAppearanceLightStatusBars(light && !isNight(activity));
    }

    // check xem có đang dùng giao diện tối không
    public static boolean isNight(Context ctx) {
        return (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    public static int dp(View v, float dp) {
        return Math.round(dp * v.getResources().getDisplayMetrics().density);
    }
}
