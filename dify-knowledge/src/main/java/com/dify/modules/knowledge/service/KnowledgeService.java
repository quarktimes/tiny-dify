package com.dify.modules.knowledge.service;

import com.dify.common.web.PageResult;
import com.dify.modules.knowledge.dto.ChunkResult;
import com.dify.modules.knowledge.entity.KnowledgeBasePo;
import com.dify.modules.knowledge.entity.KnowledgeDocumentPo;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 知识库服务接口 — 供其他模块（chat）调用。
 */
public interface KnowledgeService {

    // ========== 知识库 CRUD ==========

    KnowledgeBasePo createBase(String name, String description);

    void deleteBase(Long id);

    PageResult<KnowledgeBasePo> listBases(String name, int page, int size);

    KnowledgeBasePo getBase(Long id);

    KnowledgeBasePo updateBase(Long id, String name, String description, Boolean enabled);

    // ========== 文档管理 ==========

    /**
     * 上传文档。校验文件类型和大小，保存到磁盘，提交异步处理任务。
     *
     * @return documentId 等基本信息
     */
    KnowledgeDocumentPo uploadDocument(Long knowledgeBaseId, MultipartFile file);

    /**
     * 逻辑删除文档，同时逻辑删除 pgvector 中的 chunk。
     */
    void deleteDocument(Long documentId);

    /**
     * 分页查询知识库下的文档列表。
     */
    PageResult<KnowledgeDocumentPo> listDocuments(Long knowledgeBaseId, int page, int size);

    /**
     * 查询单个文档详情。
     */
    KnowledgeDocumentPo getDocument(Long documentId);

    /**
     * 查询文档的分块列表（从 pgvector 读取）。
     */
    List<ChunkResult> getDocumentChunks(Long documentId);

    // ========== 检索（供 chat/ 模块调用） ==========

    /**
     * 检索相关知识上下文。封装了 embedding + pgvector 搜索。
     *
     * @param agentId      Agent ID
     * @param userMessage  用户当前消息（会被向量化后作为查询）
     * @param topK         返回条数
     * @return 格式化的上下文文本，无匹配时返回空字符串
     */
    String retrieveContext(Long agentId, String userMessage, int topK);

    /**
     * 按指定知识库列表检索。供工作流 KnowledgeNodeExecutor 调用。
     *
     * @param kbIds     知识库 ID 列表
     * @param query     查询文本（会被向量化后搜索）
     * @param topK      每个知识库返回的条数
     * @param threshold 相似度阈值（0~1），低于此值的结果被过滤
     * @return 格式化的上下文文本，无匹配时返回空字符串
     */
    String searchChunks(List<Long> kbIds, String query, int topK, double threshold);

    // ========== Agent 关联 ==========

    void bindAgent(Long agentId, Long knowledgeBaseId);

    void unbindAgent(Long agentId, Long knowledgeBaseId);

    List<Long> getKnowledgeBaseIdsByAgent(Long agentId);
}
