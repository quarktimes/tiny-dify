package com.dify.common.http;

import lombok.Getter;

@Getter
public class LlmApiException extends RuntimeException {

    public enum Type {
        TIMEOUT,
        AUTH_FAILED,
        RATE_LIMITED,
        UNKNOWN
    }

    private final Type type;
    private final int httpStatus;

    public LlmApiException(Type type, String message) {
        this(type, 0, message, null);
    }

    public LlmApiException(Type type, String message, Throwable cause) {
        this(type, 0, message, cause);
    }

    public LlmApiException(Type type, int httpStatus, String message, Throwable cause) {
        super(message, cause);
        this.type = type;
        this.httpStatus = httpStatus;
    }
}
