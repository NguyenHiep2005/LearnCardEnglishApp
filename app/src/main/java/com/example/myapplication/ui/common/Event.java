package com.example.myapplication.ui.common;

/**
 * Bọc dữ liệu cho sự kiện chỉ xử lý MỘT lần (toast, chuyển màn hình...).
 * LiveData phát lại giá trị cuối khi xoay màn hình; Event tránh việc toast hiện lại.
 */
public class Event<T> {
    private final T content;
    private boolean handled = false;

    public Event(T content) { this.content = content; }

    /** Trả về nội dung nếu chưa xử lý, ngược lại null. */
    public T consume() {
        if (handled) return null;
        handled = true;
        return content;
    }

    public T peek() { return content; }
}
