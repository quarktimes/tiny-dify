package com.dify.modules.agent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class AgentCreateRequest {

    @NotBlank(message = "名称不能为空")
    private String name;

    private String description;

    @NotBlank(message = "系统提示词不能为空")
    private String systemPrompt;

    @NotNull(message = "供应商不能为空")
    private Long providerId;

    @NotBlank(message = "模型名称不能为空")
    private String modelName;

    private BigDecimal temperature;

    private BigDecimal topP;

    private Integer maxTokens;

    private Integer maxContextTurns;

    private List<Long> toolIds;

    /** 关联的工作流 ID */
    private Long workflowId;
}
