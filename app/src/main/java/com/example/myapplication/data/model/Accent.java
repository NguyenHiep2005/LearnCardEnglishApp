package com.example.myapplication.data.model;

import java.util.Locale;

/** Giọng phát âm tiếng Anh: Mỹ (US) hoặc Anh (UK). */
public enum Accent {
    US(Locale.US),
    UK(Locale.UK);

    public final Locale locale;

    Accent(Locale locale) { this.locale = locale; }

    /** Đọc từ giá trị đã lưu; giá trị lạ -> US. */
    public static Accent from(String name) {
        for (Accent a : values()) if (a.name().equals(name)) return a;
        return US;
    }
}
