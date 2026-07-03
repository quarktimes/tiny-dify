package com.dify.modules.knowledge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@TableName("t_agent_knowledge_base")
public class AgentKnowledgeBasePo {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long agentId;
    private Long knowledgeBaseId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
