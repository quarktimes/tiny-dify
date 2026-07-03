package com.dify.modules.provider.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@AllArgsConstructor
public class ConnectionTestResult {

    private boolean success;

    private long latencyMs;

    private int modelCount;

    private String errorMessage;

    public static ConnectionTestResult ok(long latencyMs, int modelCount) {
        return ConnectionTestResult.builder()
                .success(true)
                .latencyMs(latencyMs)
                .modelCount(modelCount)
                .build();
    }

    public static ConnectionTestResult fail(long latencyMs, String errorMessage) {
        return ConnectionTestResult.builder()
                .success(false)
                .latencyMs(latencyMs)
                .modelCount(0)
                .errorMessage(errorMessage)
                .build();
    }
}
