package com.dify.common.http;

@FunctionalInterface
public interface LlmStreamCallback {

    void onLine(String data);

    default void onComplete() {
    }

    default void onError(LlmApiException exception) {
    }
}
