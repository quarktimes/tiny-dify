package com.dify.modules.workflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_workflow_run")
public class WorkflowRunPo {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long workflowId;
    private String status;       // RUNNING / SUCCESS / FAILED
    private String input;
    private String output;
    private String error;
    private Integer elapsedMs;
    private LocalDateTime createdAt;
    private LocalDateTime finishedAt;
}
