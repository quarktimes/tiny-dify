package com.dify.modules.mcp.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class McpServerDetailVo {
    private Long id;
    private String name;
    private String description;
    private String protocol;
    private String url;
    private String config;
    private Boolean enabled;
    private List<McpToolVo> tools;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
