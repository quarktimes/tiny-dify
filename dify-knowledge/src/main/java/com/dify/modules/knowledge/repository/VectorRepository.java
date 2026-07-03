package com.dify.modules.knowledge.repository;

import com.pgvector.PGvector;
import lombok.Data;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.util.List;

/**
 * pgvector 向量存储库。
 * 使用 JdbcTemplate 直连，不经过 MyBatis-Plus。
 */
@Repository
public class VectorRepository {

    private final JdbcTemplate jdbc;

    public VectorRepository(@Qualifier("pgvectorJdbcTemplate") JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 插入一条向量记录 */
    public void insert(Long documentId, Long knowledgeBaseId, int chunkIndex, String content, int tokenCount, float[] embedding) {
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO knowledge_embedding (document_id, knowledge_base_id, chunk_index, content, token_count, embedding) " +
                            "VALUES (?, ?, ?, ?, ?, ?::vector)");
            ps.setLong(1, documentId);
            ps.setLong(2, knowledgeBaseId);
            ps.setInt(3, chunkIndex);
            ps.setString(4, content);
            ps.setInt(5, tokenCount);
            ps.setObject(6, new PGvector(embedding));
            return ps;
        });
    }

    /** 批量插入 */
    public void batchInsert(List<InsertRecord> records) {
        jdbc.batchUpdate("INSERT INTO knowledge_embedding (document_id, knowledge_base_id, chunk_index, content, token_count, embedding) " +
                        "VALUES (?, ?, ?, ?, ?, ?::vector)",
                records,
                100,
                (ps, record) -> {
                    ps.setLong(1, record.documentId);
                    ps.setLong(2, record.knowledgeBaseId);
                    ps.setInt(3, record.chunkIndex);
                    ps.setString(4, record.content);
                    ps.setInt(5, record.tokenCount);
                    ps.setObject(6, new PGvector(record.embedding));
                });
    }

    /** 检索与查询向量最相似的 topK 条 */
    public List<SimilarityResult> search(float[] queryVec, int topK) {
        String sql = "SELECT document_id, chunk_index, content, " +
                "1 - (embedding <=> ?::vector) AS similarity " +
                "FROM knowledge_embedding " +
                "WHERE deleted = 0 " +
                "ORDER BY embedding <=> ?::vector " +
                "LIMIT ?";
        return jdbc.query(sql,
                BeanPropertyRowMapper.newInstance(SimilarityResult.class),
                new PGvector(queryVec), new PGvector(queryVec), topK);
    }

    /** 带知识库过滤的检索 */
    public List<SimilarityResult> searchByKnowledgeBase(float[] queryVec, Long knowledgeBaseId, int topK) {
        String sql = "SELECT ke.document_id, ke.chunk_index, ke.content, " +
                "1 - (ke.embedding <=> ?::vector) AS similarity " +
                "FROM knowledge_embedding ke " +
                "JOIN t_knowledge_document d ON d.id = ke.document_id " +
                "WHERE d.knowledge_base_id = ? AND d.deleted = 0 AND ke.deleted = 0 " +
                "ORDER BY ke.embedding <=> ?::vector " +
                "LIMIT ?";
        return jdbc.query(sql,
                BeanPropertyRowMapper.newInstance(SimilarityResult.class),
                new PGvector(queryVec), knowledgeBaseId, new PGvector(queryVec), topK);
    }

    /** 逻辑删除文档的所有向量 */
    public void deleteByDocumentId(Long documentId) {
        jdbc.update("UPDATE knowledge_embedding SET deleted = 1 WHERE document_id = ?", documentId);
    }

    /** 统计文档的向量数量 */
    public int countByDocumentId(Long documentId) {
        Integer cnt = jdbc.queryForObject(
                "SELECT COUNT(*) FROM knowledge_embedding WHERE document_id = ? AND deleted = 0",
                Integer.class, documentId);
        return cnt != null ? cnt : 0;
    }

    /** 查询文档的所有 chunk（分块），按 chunk_index 排序 */
    public List<ChunkResult> findChunksByDocumentId(Long documentId) {
        String sql = "SELECT chunk_index, content, token_count FROM knowledge_embedding WHERE document_id = ? AND deleted = 0 ORDER BY chunk_index";
        return jdbc.query(sql,
                BeanPropertyRowMapper.newInstance(ChunkResult.class),
                documentId);
    }

    @Data
    public static class InsertRecord {
        private final Long documentId;
        private final Long knowledgeBaseId;
        private final int chunkIndex;
        private final String content;
        private final int tokenCount;
        private final float[] embedding;
    }

    @Data
    public static class SimilarityResult {
        private Long documentId;
        private Integer chunkIndex;
        private String content;
        private Double similarity;
    }

    @Data
    public static class ChunkResult {
        private Integer chunkIndex;
        private String content;
        private Integer tokenCount;
    }
}
