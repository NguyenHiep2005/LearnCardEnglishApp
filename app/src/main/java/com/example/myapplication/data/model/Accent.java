package com.example.myapplication.data.model;

import java.util.Locale;

// giọng đọc: Mỹ (US) hoặc Anh (UK)
public enum Accent {
    US(Locale.US),
    UK(Locale.UK);

    public final Locale locale;

    Accent(Locale locale) { this.locale = locale; }

    // lấy giọng từ giá trị đã lưu, không khớp thì mặc định US
    public static Accent from(String name) {
        for (Accent a : values()) if (a.name().equals(name)) return a;
        return US;
    }
}
