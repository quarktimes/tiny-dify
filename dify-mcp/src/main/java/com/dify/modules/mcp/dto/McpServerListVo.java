package com.dify.modules.mcp.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class McpServerListVo {
    private Long id;
    private String name;
    private String description;
    private String protocol;
    private String url;
    private Boolean enabled;
    private int toolCount;
    private LocalDateTime createdAt;
}
