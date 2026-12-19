package com.example.myapplication.ui.common;

// lỗi của 1 ô nhập trên màn hình
public class FieldError<F extends Enum<F>> {
    public final F field;
    public final String message;

    public FieldError(F field, String message) {
        this.field = field;
        this.message = message;
    }
}
