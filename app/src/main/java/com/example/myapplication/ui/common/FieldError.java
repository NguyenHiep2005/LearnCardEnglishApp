package com.example.myapplication.ui.common;

/** Lỗi gắn với một ô nhập cụ thể; F là enum các ô của màn hình. */
public class FieldError<F extends Enum<F>> {
    public final F field;
    public final String message;

    public FieldError(F field, String message) {
        this.field = field;
        this.message = message;
    }
}
