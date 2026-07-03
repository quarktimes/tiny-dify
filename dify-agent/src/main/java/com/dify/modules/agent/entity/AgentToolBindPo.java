package com.dify.modules.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@TableName("agent_tool")
public class AgentToolBindPo {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long agentId;

    private Long toolId;

    private LocalDateTime createdAt;
}
