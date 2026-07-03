package com.dify.modules.agent.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.dify.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@TableName(value = "t_agent", autoResultMap = true)
public class AgentPo extends BaseEntity {

    private String name;

    private String description;

    private String systemPrompt;

    private Long modelConfigId;

    private Long providerId;

    private String modelName;

    private BigDecimal temperature;

    private BigDecimal topP;

    private Integer maxTokens;

    private Integer maxContextTurns;

    @TableField("is_enabled")
    private Boolean enabled;

    private Integer sortOrder;

    /** 关联的工作流 ID */
    private Long workflowId;
}
