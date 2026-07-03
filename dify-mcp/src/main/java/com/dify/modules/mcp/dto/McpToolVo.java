package com.dify.modules.mcp.dto;

import lombok.Data;

@Data
public class McpToolVo {
    private Long id;
    private String name;
    private String description;
    private String inputSchema;
    private Long mcpServerId;
    private String mcpServerName;
}
