package com.example.myapplication.ui.common;

// dùng cho những việc chỉ chạy 1 lần như toast, chuyển màn hình
// nếu không có thì xoay màn hình toast sẽ hiện lại
public class Event<T> {
    private final T content;
    private boolean handled = false;

    public Event(T content) { this.content = content; }

    // chưa dùng thì trả về dữ liệu, dùng rồi thì trả null
    public T consume() {
        if (handled) return null;
        handled = true;
        return content;
    }

    public T peek() { return content; }
}
