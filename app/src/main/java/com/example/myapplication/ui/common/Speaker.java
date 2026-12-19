package com.example.myapplication.ui.common;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.example.myapplication.R;
import com.example.myapplication.data.SessionManager;
import com.example.myapplication.data.model.Accent;

import java.util.Locale;
import java.util.Set;

// đọc từ tiếng anh bằng TextToSpeech, giọng US hoặc UK tùy người dùng chọn
// thoát màn hình thì tự giải phóng
public final class Speaker implements DefaultLifecycleObserver {

    private final Context ctx;
    private final TextToSpeech tts;
    private boolean ready;
    private String pendingText;
    private Accent pendingAccent;
    private Accent warned; // chỉ báo đang tải giọng 1 lần thôi

    public Speaker(Context ctx, LifecycleOwner owner) {
        this.ctx = ctx;
        owner.getLifecycle().addObserver(this);
        tts = new TextToSpeech(ctx.getApplicationContext(), status -> {
            ready = status == TextToSpeech.SUCCESS;
            if (!ready) {
                if (pendingText != null) toast(ctx.getString(R.string.tts_unavailable));
            } else if (pendingText != null) {
                speak(pendingText, pendingAccent);
            }
            pendingText = null;
        });
    }

    // đọc bằng giọng đã chọn trong phần Cá nhân
    public void speak(String text) {
        speak(text, SessionManager.get(ctx).accent());
    }

    public void speak(String text, Accent accent) {
        if (text == null || text.trim().isEmpty()) return;
        if (!ready) {             // chưa khởi động xong thì đợi xong rồi đọc
            pendingText = text;
            pendingAccent = accent;
            return;
        }
        int r = tts.setLanguage(accent.locale);
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            toast(ctx.getString(R.string.voice_missing, accent.name()));
            return;
        }
        // máy chưa tải giọng thì setLanguage vẫn chạy nhưng đọc sai giọng
        // nên phải tự tìm đúng giọng, không có thì báo cho người dùng
        Voice v = bestVoice(accent.locale);
        if (v != null) {
            tts.setVoice(v);
        } else if (!accent.equals(warned)) {
            warned = accent;
            toast(ctx.getString(R.string.voice_downloading, accent.name()));
        }
        tts.speak(text.trim(), TextToSpeech.QUEUE_FLUSH, null, "learncard");
    }

    // tìm giọng có sẵn trên máy đúng US/UK, ưu tiên offline và chất lượng cao
    private Voice bestVoice(Locale locale) {
        Set<Voice> voices;
        try {
            voices = tts.getVoices();
        } catch (RuntimeException e) {   // 1 số máy cũ bị lỗi chỗ này
            return null;
        }
        if (voices == null) return null;
        Voice best = null;
        for (Voice v : voices) {
            if (!locale.equals(v.getLocale())) continue;
            if (v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue;
            if (best == null || score(v) > score(best)) best = v;
        }
        return best;
    }

    private static int score(Voice v) {
        return v.getQuality() + (v.isNetworkConnectionRequired() ? 0 : 1000);
    }

    private void toast(String msg) {
        Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onDestroy(@NonNull LifecycleOwner owner) {
        tts.stop();
        tts.shutdown();
    }
}
