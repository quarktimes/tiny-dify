package com.dify.modules.agent.controller;

import com.dify.common.web.PageResult;
import com.dify.common.web.Result;
import com.dify.modules.agent.service.AgentService;
import com.dify.modules.agent.dto.AgentCreateRequest;
import com.dify.modules.agent.dto.AgentDetailResponse;
import com.dify.modules.agent.dto.AgentListQuery;
import com.dify.modules.agent.dto.AgentListVo;
import com.dify.modules.agent.dto.AgentUpdateRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/agents")
@RequiredArgsConstructor
public class AgentController {

    private final AgentService agentService;

    @PostMapping
    public Result<AgentDetailResponse> create(@Valid @RequestBody AgentCreateRequest request) {
        return Result.ok(agentService.create(request));
    }

    @GetMapping
    public PageResult<AgentListVo> list(AgentListQuery query) {
        return agentService.list(query);
    }

    @PutMapping("/{id}")
    public Result<AgentDetailResponse> update(@PathVariable Long id,
                                               @Valid @RequestBody AgentUpdateRequest request) {
        return Result.ok(agentService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        agentService.delete(id);
        return Result.ok();
    }

    @GetMapping("/{id}")
    public Result<AgentDetailResponse> getDetail(@PathVariable Long id) {
        return Result.ok(agentService.getDetail(id));
    }

    @PutMapping("/{id}/tools")
    public Result<AgentDetailResponse> putTools(@PathVariable Long id,
                                                 @RequestBody List<Long> toolIds) {
        return Result.ok(agentService.putTools(id, toolIds));
    }
}
