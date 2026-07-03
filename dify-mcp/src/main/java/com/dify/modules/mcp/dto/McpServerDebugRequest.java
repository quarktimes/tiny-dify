package com.dify.modules.mcp.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.Map;

@Getter
@Setter
public class McpServerDebugRequest {
    private String toolName;
    private Map<String, Object> arguments;
}
