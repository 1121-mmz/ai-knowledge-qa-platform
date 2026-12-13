package com.dingxirun.kbqa.common;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    BAD_REQUEST(40001, "请求参数错误", HttpStatus.BAD_REQUEST),
    UNAUTHORIZED(40101, "未登录或登录已过期", HttpStatus.UNAUTHORIZED),
    FORBIDDEN(40301, "没有权限执行该操作", HttpStatus.FORBIDDEN),
    NOT_FOUND(40401, "数据不存在", HttpStatus.NOT_FOUND),
    CONFLICT(40901, "数据状态冲突", HttpStatus.CONFLICT),
    ILLEGAL_STATE(40902, "非法的状态流转", HttpStatus.CONFLICT),
    UNPROCESSABLE(42201, "业务数据无法处理", HttpStatus.UNPROCESSABLE_ENTITY),
    RAG_UNAVAILABLE(50201, "RAG 服务不可用", HttpStatus.BAD_GATEWAY),
    INTERNAL_ERROR(50001, "系统内部错误", HttpStatus.INTERNAL_SERVER_ERROR);

    private final int code;
    private final String message;
    private final HttpStatus httpStatus;

    ErrorCode(int code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    public int code() {
        return code;
    }

    public String message() {
        return message;
    }

    public HttpStatus httpStatus() {
        return httpStatus;
    }
}
