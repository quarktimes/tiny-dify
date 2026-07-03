package com.dify.modules.agent.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class AgentDetailResponse {

    private Long id;
    private String name;
    private String description;
    private String systemPrompt;
    private Long providerId;
    private String providerName;
    private String modelName;
    private BigDecimal temperature;
    private BigDecimal topP;
    private Integer maxTokens;
    private Integer maxContextTurns;
    private Boolean enabled;

    /** 关联的工作流 ID */
    private Long workflowId;
    private Integer sortOrder;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private List<AgentTool> tools;

    @Data
    public static class AgentTool {
        private Long id;
        private Long toolId;
        private String toolName;
        private Long mcpServerId;
        private String mcpServerName;
    }
}
