package com.dify.modules.workflow.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 工作流详情响应，包含完整节点和边。
 */
@Data
public class WorkflowDetailResponse {
    private Long id;
    private String name;
    private String description;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private List<WorkflowNodeDto> nodes;
    private List<WorkflowEdgeDto> edges;
}
