package com.dify.modules.workflow.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.dify.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("t_workflow_edge")
public class WorkflowEdgePo extends BaseEntity {
    private Long workflowId;
    private Long sourceNodeId;
    private Long targetNodeId;
    private String sourceLabel;
    private Integer sortOrder;
}
