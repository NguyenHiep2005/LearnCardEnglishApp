package com.example.myapplication.ui.common;

import android.app.Activity;
import android.content.res.Configuration;
import android.content.Context;
import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

/** Tiện ích chung cho giao diện tràn viền (edge-to-edge, bắt buộc từ Android 15). */
public final class UiUtils {
    private UiUtils() {}

    /**
     * Thêm padding bằng chiều cao thanh trạng thái / thanh điều hướng vào view.
     * Trái/phải luôn được cộng (khi xoay ngang, thanh điều hướng hoặc tai thỏ nằm ở cạnh bên;
     * khi dọc thì bằng 0).
     */
    public static void applyInsets(View view, boolean top, boolean bottom) {
        applyInsets(view, top, bottom, true);
    }

    /** Như trên, nhưng có thể bỏ phần trái/phải (khi các view con tự chừa lề bên). */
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

    /** true = biểu tượng thanh trạng thái màu tối (nền sáng). */
    public static void lightStatusBar(Activity activity, boolean light) {
        WindowCompat.getInsetsController(activity.getWindow(), activity.getWindow().getDecorView())
                .setAppearanceLightStatusBars(light && !isNight(activity));
    }

    /** App đang hiển thị giao diện tối? */
    public static boolean isNight(Context ctx) {
        return (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    public static int dp(View v, float dp) {
        return Math.round(dp * v.getResources().getDisplayMetrics().density);
    }
}
