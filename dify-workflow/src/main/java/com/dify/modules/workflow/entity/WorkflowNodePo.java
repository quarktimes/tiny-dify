package com.dify.modules.workflow.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.dify.common.entity.BaseEntity;
import com.dify.modules.workflow.service.NodeConfig;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("t_workflow_node")
public class WorkflowNodePo extends BaseEntity {
    private Long workflowId;
    private String name;
    private String type;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private NodeConfig config;

    private Integer sortOrder;
}
