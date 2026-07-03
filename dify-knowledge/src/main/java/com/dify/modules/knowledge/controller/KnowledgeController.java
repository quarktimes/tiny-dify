package com.dify.modules.knowledge.controller;

import com.dify.common.web.Result;
import com.dify.modules.knowledge.service.KnowledgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Agent 知识库关联 API。
 */
@RestController
@RequestMapping("/api/v1/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    @PostMapping("/agents/{agentId}/bind/{kbId}")
    public Result<Void> bindAgent(@PathVariable Long agentId, @PathVariable Long kbId) {
        knowledgeService.bindAgent(agentId, kbId);
        return Result.ok();
    }

    @DeleteMapping("/agents/{agentId}/unbind/{kbId}")
    public Result<Void> unbindAgent(@PathVariable Long agentId, @PathVariable Long kbId) {
        knowledgeService.unbindAgent(agentId, kbId);
        return Result.ok();
    }

    @GetMapping("/agents/{agentId}/bases")
    public Result<List<Long>> getAgentKnowledgeBaseIds(@PathVariable Long agentId) {
        return Result.ok(knowledgeService.getKnowledgeBaseIdsByAgent(agentId));
    }
}
