package com.dify.modules.mcp.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class McpServerDebugResponse {
    private String result;
    private long elapsedMs;

    public McpServerDebugResponse(String result, long elapsedMs) {
        this.result = result;
        this.elapsedMs = elapsedMs;
    }
}
