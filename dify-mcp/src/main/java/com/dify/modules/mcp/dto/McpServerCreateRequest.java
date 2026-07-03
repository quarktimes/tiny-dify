package com.dify.modules.mcp.dto;

import lombok.Data;

@Data
public class McpServerCreateRequest {
    private String name;
    private String description;
    private String url;
    private String config;
    private Boolean enabled;
}
