package com.dingxirun.kbqa.common;

import java.time.Instant;

public record Result<T>(int code, String message, T data, Instant timestamp) {

    public static <T> Result<T> ok(T data) {
        return new Result<>(0, "success", data, Instant.now());
    }

    public static Result<Void> ok() {
        return new Result<>(0, "success", null, Instant.now());
    }

    public static <T> Result<T> fail(int code, String message, T data) {
        return new Result<>(code, message, data, Instant.now());
    }

    public static Result<Void> fail(int code, String message) {
        return new Result<>(code, message, null, Instant.now());
    }
}
