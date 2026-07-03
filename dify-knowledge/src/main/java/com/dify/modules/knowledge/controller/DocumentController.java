package com.dify.modules.knowledge.controller;

import com.dify.common.web.PageResult;
import com.dify.common.web.Result;
import com.dify.modules.knowledge.service.KnowledgeService;
import com.dify.modules.knowledge.dto.ChunkResult;
import com.dify.modules.knowledge.entity.KnowledgeDocumentPo;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class DocumentController {

    private final KnowledgeService knowledgeService;

    @PostMapping("/api/v1/knowledge-bases/{kbId}/documents")
    public Result<KnowledgeDocumentPo> uploadDocument(
            @PathVariable Long kbId,
            @RequestParam("file") MultipartFile file) {
        return Result.ok(knowledgeService.uploadDocument(kbId, file));
    }

    @GetMapping("/api/v1/knowledge-bases/{kbId}/documents")
    public PageResult<KnowledgeDocumentPo> listDocuments(
            @PathVariable Long kbId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return knowledgeService.listDocuments(kbId, page, size);
    }

    @GetMapping("/api/v1/documents/{id}")
    public Result<KnowledgeDocumentPo> getDocument(@PathVariable Long id) {
        return Result.ok(knowledgeService.getDocument(id));
    }

    @GetMapping("/api/v1/documents/{id}/chunks")
    public Result<List<ChunkResult>> getDocumentChunks(@PathVariable Long id) {
        return Result.ok(knowledgeService.getDocumentChunks(id));
    }

    @DeleteMapping("/api/v1/documents/{id}")
    public Result<Void> deleteDocument(@PathVariable Long id) {
        knowledgeService.deleteDocument(id);
        return Result.ok();
    }
}
