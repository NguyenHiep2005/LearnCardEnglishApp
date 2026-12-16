package com.example.myapplication.data;

/** Kết quả một lần gọi API: đang tải / thành công / lỗi. */
public final class Result<T> {
    public enum Status { LOADING, SUCCESS, ERROR }

    public final Status status;
    public final T data;
    public final String error;
    /** Mã HTTP khi lỗi từ server (0 nếu lỗi mạng). */
    public final int code;

    private Result(Status status, T data, String error, int code) {
        this.status = status; this.data = data; this.error = error; this.code = code;
    }

    public static <T> Result<T> loading() { return new Result<>(Status.LOADING, null, null, 0); }
    public static <T> Result<T> success(T data) { return new Result<>(Status.SUCCESS, data, null, 0); }
    public static <T> Result<T> error(String msg, int code) { return new Result<>(Status.ERROR, null, msg, code); }

    public boolean isLoading() { return status == Status.LOADING; }
    public boolean isSuccess() { return status == Status.SUCCESS; }
    public boolean isError() { return status == Status.ERROR; }
}
