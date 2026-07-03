package com.dify.modules.workflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_workflow_node_run")
public class WorkflowNodeRunPo {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long workflowRunId;
    private String nodeKey;
    private String nodeType;
    private String status;       // RUNNING / SUCCESS / FAILED
    private String outputs;      // JSON — ctx snapshot
    private String error;
    private Integer elapsedMs;
    private LocalDateTime createdAt;
    private LocalDateTime finishedAt;
}
