package com.dify.modules.workflow.service;

import com.dify.common.web.PageResult;
import com.dify.modules.workflow.dto.WorkflowDetailResponse;
import com.dify.modules.workflow.dto.WorkflowSaveRequest;
import com.dify.modules.workflow.entity.WorkflowPo;

/**
 * 工作流服务接口。
 */
public interface WorkflowService {

    WorkflowDetailResponse create(WorkflowSaveRequest request);

    PageResult<WorkflowPo> list(String name, int page, int size);

    WorkflowDetailResponse getDetail(Long id);

    WorkflowDetailResponse update(Long id, WorkflowSaveRequest request);

    void delete(Long id);
}
