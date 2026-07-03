package com.dify.modules.agent.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class AgentUpdateRequest {

    private String name;

    private String description;

    private String systemPrompt;

    private Long providerId;

    private String modelName;

    private BigDecimal temperature;

    private BigDecimal topP;

    private Integer maxTokens;

    private Integer maxContextTurns;

    private List<Long> toolIds;

    /** 关联的工作流 ID */
    private Long workflowId;
}
