package com.dify.modules.workflow.controller;

import com.dify.common.web.PageResult;
import com.dify.common.web.Result;
import com.dify.modules.workflow.service.WorkflowService;
import com.dify.modules.workflow.dto.WorkflowDetailResponse;
import com.dify.modules.workflow.dto.WorkflowSaveRequest;
import com.dify.modules.workflow.entity.WorkflowPo;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/workflows")
@RequiredArgsConstructor
public class WorkflowController {

    private final WorkflowService workflowService;

    @PostMapping
    public Result<WorkflowDetailResponse> create(@RequestBody WorkflowSaveRequest request) {
        return Result.ok(workflowService.create(request));
    }

    @GetMapping
    public PageResult<WorkflowPo> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String name) {
        return workflowService.list(name, page, size);
    }

    @GetMapping("/{id}")
    public Result<WorkflowDetailResponse> getDetail(@PathVariable Long id) {
        return Result.ok(workflowService.getDetail(id));
    }

    @PutMapping("/{id}")
    public Result<WorkflowDetailResponse> update(@PathVariable Long id,
                                                  @RequestBody WorkflowSaveRequest request) {
        return Result.ok(workflowService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        workflowService.delete(id);
        return Result.ok();
    }
}
