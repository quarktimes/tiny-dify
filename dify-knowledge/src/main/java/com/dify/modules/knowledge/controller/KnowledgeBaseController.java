package com.dify.modules.knowledge.controller;

import com.dify.common.web.PageResult;
import com.dify.common.web.Result;
import com.dify.modules.knowledge.service.KnowledgeService;
import com.dify.modules.knowledge.dto.CreateKnowledgeBaseRequest;
import com.dify.modules.knowledge.dto.UpdateKnowledgeBaseRequest;
import com.dify.modules.knowledge.entity.KnowledgeBasePo;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/knowledge-bases")
@RequiredArgsConstructor
public class KnowledgeBaseController {

    private final KnowledgeService knowledgeService;

    @PostMapping
    public Result<KnowledgeBasePo> createBase(@RequestBody CreateKnowledgeBaseRequest request) {
        return Result.ok(knowledgeService.createBase(request.getName(), request.getDescription()));
    }

    @GetMapping
    public PageResult<KnowledgeBasePo> listBases(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String name) {
        return knowledgeService.listBases(name, page, size);
    }

    @GetMapping("/{id}")
    public Result<KnowledgeBasePo> getBase(@PathVariable Long id) {
        return Result.ok(knowledgeService.getBase(id));
    }

    @PutMapping("/{id}")
    public Result<KnowledgeBasePo> updateBase(@PathVariable Long id,
                                               @RequestBody UpdateKnowledgeBaseRequest request) {
        return Result.ok(knowledgeService.updateBase(id, request.getName(), request.getDescription(), request.getEnabled()));
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteBase(@PathVariable Long id) {
        knowledgeService.deleteBase(id);
        return Result.ok();
    }
}
