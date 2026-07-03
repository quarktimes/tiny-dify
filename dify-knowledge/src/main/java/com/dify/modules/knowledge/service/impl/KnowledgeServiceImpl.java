package com.dify.modules.knowledge.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dify.common.exception.BizException;
import com.dify.common.exception.ErrorCode;
import com.dify.common.web.PageResult;
import com.dify.modules.knowledge.service.DocumentProcessor;
import com.dify.modules.knowledge.service.KnowledgeService;
import com.dify.modules.knowledge.dto.ChunkResult;
import com.dify.modules.knowledge.config.KnowledgeProperties;
import com.dify.modules.knowledge.entity.AgentKnowledgeBasePo;
import com.dify.modules.knowledge.entity.KnowledgeBasePo;
import com.dify.modules.knowledge.entity.KnowledgeDocumentPo;
import com.dify.modules.knowledge.service.EmbeddingClient;
import com.dify.modules.knowledge.repository.VectorRepository;
import com.dify.modules.knowledge.mapper.AgentKnowledgeBaseMapper;
import com.dify.modules.knowledge.mapper.KnowledgeBaseMapper;
import com.dify.modules.knowledge.mapper.KnowledgeDocumentMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 知识库服务实现。
 * 上传流程：uploadDocument() → DocumentProcessor.process() → 解析 → 分块 → 向量化 → 存储
 */
@Slf4j
@Service
public class KnowledgeServiceImpl implements KnowledgeService {

    private static final Set<String> ALLOWED_TYPES = Set.of("txt", "md", "pdf");
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024; // 10MB

    private final KnowledgeBaseMapper baseMapper;
    private final KnowledgeDocumentMapper documentMapper;
    private final AgentKnowledgeBaseMapper agentKbMapper;
    private final DocumentProcessor documentProcessor;
    private final EmbeddingClient embeddingClient;
    private final VectorRepository vectorRepository;
    private final KnowledgeProperties properties;

    public KnowledgeServiceImpl(KnowledgeBaseMapper baseMapper,
                                KnowledgeDocumentMapper documentMapper,
                                AgentKnowledgeBaseMapper agentKbMapper,
                                DocumentProcessor documentProcessor,
                                EmbeddingClient embeddingClient,
                                VectorRepository vectorRepository,
                                KnowledgeProperties properties) {
        this.baseMapper = baseMapper;
        this.documentMapper = documentMapper;
        this.agentKbMapper = agentKbMapper;
        this.documentProcessor = documentProcessor;
        this.embeddingClient = embeddingClient;
        this.vectorRepository = vectorRepository;
        this.properties = properties;
    }

    // ========== 知识库 CRUD ==========

    @Override
    @Transactional
    public KnowledgeBasePo createBase(String name, String description) {
        KnowledgeBasePo po = new KnowledgeBasePo();
        po.setName(name);
        po.setDescription(description);
        baseMapper.insert(po);
        return po;
    }

    @Override
    @Transactional
    public void deleteBase(Long id) {
        KnowledgeBasePo base = baseMapper.selectById(id);
        if (base == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "知识库不存在");
        }
        // 级联逻辑删除文档
        List<KnowledgeDocumentPo> docs = documentMapper.selectList(
                Wrappers.<KnowledgeDocumentPo>lambdaQuery()
                        .eq(KnowledgeDocumentPo::getKnowledgeBaseId, id)
                        .eq(KnowledgeDocumentPo::getDeleted, 0));
        for (KnowledgeDocumentPo doc : docs) {
            vectorRepository.deleteByDocumentId(doc.getId());
        }
        documentMapper.delete(
                Wrappers.<KnowledgeDocumentPo>lambdaUpdate()
                        .eq(KnowledgeDocumentPo::getKnowledgeBaseId, id));
        // 逻辑删除知识库
        baseMapper.deleteById(id);
    }

    @Override
    public PageResult<KnowledgeBasePo> listBases(String name, int page, int size) {
        Page<KnowledgeBasePo> p = new Page<>(page, size);
        baseMapper.selectPage(p,
                Wrappers.<KnowledgeBasePo>lambdaQuery()
                        .like(name != null && !name.isBlank(), KnowledgeBasePo::getName, name)
                        .orderByDesc(KnowledgeBasePo::getUpdatedAt));

        // 批量填充文档数量（一次查询避免 N+1）
        List<KnowledgeBasePo> records = p.getRecords();
        if (!records.isEmpty()) {
            List<Long> ids = records.stream().map(KnowledgeBasePo::getId).toList();
            List<KnowledgeDocumentPo> docs = documentMapper.selectList(
                    Wrappers.<KnowledgeDocumentPo>lambdaQuery()
                            .select(KnowledgeDocumentPo::getId, KnowledgeDocumentPo::getKnowledgeBaseId)
                            .in(KnowledgeDocumentPo::getKnowledgeBaseId, ids)
                            .eq(KnowledgeDocumentPo::getDeleted, 0));
            Map<Long, Long> countMap = docs.stream()
                    .collect(Collectors.groupingBy(
                            KnowledgeDocumentPo::getKnowledgeBaseId, Collectors.counting()));
            for (KnowledgeBasePo po : records) {
                po.setDocumentCount(countMap.getOrDefault(po.getId(), 0L).intValue());
            }
        }

        return PageResult.ok(p.getRecords(), p.getTotal(), (int) p.getCurrent(), (int) p.getSize());
    }

    @Override
    public KnowledgeBasePo getBase(Long id) {
        KnowledgeBasePo base = baseMapper.selectById(id);
        if (base == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "知识库不存在");
        }
        return base;
    }

    @Override
    @Transactional
    public KnowledgeBasePo updateBase(Long id, String name, String description, Boolean enabled) {
        KnowledgeBasePo base = baseMapper.selectById(id);
        if (base == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "知识库不存在");
        }
        if (name != null) base.setName(name);
        if (description != null) base.setDescription(description);
        if (enabled != null) base.setEnabled(enabled);
        baseMapper.updateById(base);
        return base;
    }

    // ========== 文档管理 ==========

    @Override
    public KnowledgeDocumentPo uploadDocument(Long knowledgeBaseId, MultipartFile file) {
        KnowledgeBasePo base = baseMapper.selectById(knowledgeBaseId);
        if (base == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "知识库不存在");
        }

        // 校验文件类型
        String fileName = file.getOriginalFilename();
        String fileType = fileName != null && fileName.contains(".")
                ? fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase()
                : "";
        if (!ALLOWED_TYPES.contains(fileType)) {
            throw new BizException(ErrorCode.BAD_REQUEST,
                    "不支持的文件类型: " + fileType + "，仅支持 txt/md/pdf");
        }

        // 校验文件大小
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BizException(ErrorCode.BAD_REQUEST, "文件大小不能超过 10MB");
        }

        // 保存文件到磁盘
        Path uploadDir = Path.of(properties.getUploadDir(), String.valueOf(knowledgeBaseId));
        try {
            Files.createDirectories(uploadDir);
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "创建上传目录失败");
        }
        String storeFileName = System.currentTimeMillis() + "_" + (fileName != null ? fileName : "unnamed");
        Path targetPath = uploadDir.resolve(storeFileName);
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, targetPath);
        } catch (IOException e) {
            log.error("[knowledge] file save failed: {}", targetPath, e);
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件保存失败");
        }

        // 创建文档记录
        KnowledgeDocumentPo doc = new KnowledgeDocumentPo();
        doc.setKnowledgeBaseId(knowledgeBaseId);
        doc.setFileName(fileName);
        doc.setFileSize(file.getSize());
        doc.setFileType(fileType);
        doc.setStatus("PENDING");
        doc.setFilePath(targetPath.toString());
        documentMapper.insert(doc);

        // 提交异步处理
        documentProcessor.process(doc.getId());

        return doc;
    }

    @Override
    @Transactional
    public void deleteDocument(Long documentId) {
        KnowledgeDocumentPo doc = documentMapper.selectById(documentId);
        if (doc == null) return;
        vectorRepository.deleteByDocumentId(documentId);
        documentMapper.deleteById(documentId);
    }

    @Override
    public PageResult<KnowledgeDocumentPo> listDocuments(Long knowledgeBaseId, int page, int size) {
        Page<KnowledgeDocumentPo> p = new Page<>(page, size);
        documentMapper.selectPage(p,
                Wrappers.<KnowledgeDocumentPo>lambdaQuery()
                        .eq(KnowledgeDocumentPo::getKnowledgeBaseId, knowledgeBaseId)
                        .orderByDesc(KnowledgeDocumentPo::getCreatedAt));
        return PageResult.ok(p.getRecords(), p.getTotal(), (int) p.getCurrent(), (int) p.getSize());
    }

    @Override
    public KnowledgeDocumentPo getDocument(Long documentId) {
        KnowledgeDocumentPo doc = documentMapper.selectById(documentId);
        if (doc == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "文档不存在");
        }
        return doc;
    }

    @Override
    public List<ChunkResult> getDocumentChunks(Long documentId) {
        return vectorRepository.findChunksByDocumentId(documentId).stream()
                .map(vc -> {
                    ChunkResult cr = new ChunkResult();
                    cr.setChunkIndex(vc.getChunkIndex());
                    cr.setContent(vc.getContent());
                    cr.setTokenCount(vc.getTokenCount());
                    return cr;
                })
                .toList();
    }

    // ========== 检索 ==========

    @Override
    public String searchChunks(List<Long> kbIds, String query, int topK, double threshold) {
        if (kbIds == null || kbIds.isEmpty()) return "";

        // 1. 向量化查询
        float[] queryVec = embeddingClient.embed(
                properties.getEmbedding().getBaseUrl(),
                properties.getEmbedding().getApiKey(),
                properties.getEmbedding().getModel(),
                query);

        // 2. 搜索每个知识库
        StringBuilder sb = new StringBuilder();
        for (Long kbId : kbIds) {
            List<VectorRepository.SimilarityResult> results =
                    vectorRepository.searchByKnowledgeBase(queryVec, kbId, topK);
            for (VectorRepository.SimilarityResult r : results) {
                if (r.getSimilarity() != null && r.getSimilarity() >= threshold) {
                    sb.append("<context_item>\n");
                    sb.append(r.getContent()).append("\n");
                    sb.append("</context_item>\n\n");
                }
            }
        }

        if (sb.isEmpty()) return "";

        // 3. 包装上下文文本
        return "以下是知识库中与用户问题相关的内容：\n\n"
                + sb
                + "请基于以上知识库内容回答用户的问题。如果知识库内容不足以回答问题，请如实告知用户。";
    }

    @Override
    public String retrieveContext(Long agentId, String userMessage, int topK) {
        List<Long> kbIds = getKnowledgeBaseIdsByAgent(agentId);
        if (kbIds.isEmpty()) return "";

        // 1. 向量化用户消息
        float[] queryVec = embeddingClient.embed(
                properties.getEmbedding().getBaseUrl(),
                properties.getEmbedding().getApiKey(),
                properties.getEmbedding().getModel(),
                userMessage);

        // 2. 搜索 pgvector
        List<VectorRepository.SimilarityResult> results;
        if (kbIds.size() == 1) {
            results = vectorRepository.searchByKnowledgeBase(queryVec, kbIds.get(0), topK);
        } else {
            results = vectorRepository.search(queryVec, topK);
        }

        if (results.isEmpty()) return "";

        // 3. 格式化为上下文文本
        StringBuilder sb = new StringBuilder();
        sb.append("以下是知识库中与用户问题相关的内容：\n\n");
        for (int i = 0; i < results.size(); i++) {
            VectorRepository.SimilarityResult r = results.get(i);
            sb.append("<context_item>\n");
            sb.append(r.getContent()).append("\n");
            sb.append("</context_item>\n\n");
        }
        sb.append("请基于以上知识库内容回答用户的问题。如果知识库内容不足以回答问题，请如实告知用户。");
        return sb.toString();
    }

    // ========== Agent 关联 ==========

    @Override
    @Transactional
    public void bindAgent(Long agentId, Long knowledgeBaseId) {
        AgentKnowledgeBasePo exist = agentKbMapper.selectOne(
                Wrappers.<AgentKnowledgeBasePo>lambdaQuery()
                        .eq(AgentKnowledgeBasePo::getAgentId, agentId)
                        .eq(AgentKnowledgeBasePo::getKnowledgeBaseId, knowledgeBaseId));
        if (exist == null) {
            AgentKnowledgeBasePo rel = new AgentKnowledgeBasePo();
            rel.setAgentId(agentId);
            rel.setKnowledgeBaseId(knowledgeBaseId);
            agentKbMapper.insert(rel);
        }
    }

    @Override
    @Transactional
    public void unbindAgent(Long agentId, Long knowledgeBaseId) {
        agentKbMapper.delete(
                Wrappers.<AgentKnowledgeBasePo>lambdaQuery()
                        .eq(AgentKnowledgeBasePo::getAgentId, agentId)
                        .eq(AgentKnowledgeBasePo::getKnowledgeBaseId, knowledgeBaseId));
    }

    @Override
    public List<Long> getKnowledgeBaseIdsByAgent(Long agentId) {
        return agentKbMapper.selectList(
                        Wrappers.<AgentKnowledgeBasePo>lambdaQuery()
                                .eq(AgentKnowledgeBasePo::getAgentId, agentId))
                .stream()
                .map(AgentKnowledgeBasePo::getKnowledgeBaseId)
                .toList();
    }
}
