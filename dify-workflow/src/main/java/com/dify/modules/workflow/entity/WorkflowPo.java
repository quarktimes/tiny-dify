package com.dify.modules.workflow.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.dify.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("t_workflow")
public class WorkflowPo extends BaseEntity {
    private String name;
    private String description;
    private String status;   // draft / published / disabled
}
