-- ============================================
-- pgvector 从零上手 — 完整 SQL 示例
-- ============================================

-- 1. 启用扩展（只需执行一次）
CREATE EXTENSION IF NOT EXISTS vector;

-- ============================================
-- 2. 建表
-- ============================================
-- 知识库文档块表（业务表，仍在 MySQL 中）
-- 这里只建向量表

DROP TABLE IF EXISTS knowledge_embedding CASCADE;
CREATE TABLE knowledge_embedding (
    id          BIGSERIAL       PRIMARY KEY,
    chunk_id    BIGINT          NOT NULL,       -- 关联 hify 的 t_knowledge_chunk.id
    content     TEXT            NOT NULL,       -- 文本块原文
    embedding   VECTOR(1536)    NOT NULL,       -- OpenAI text-embedding-3-small 维度
    created_at  TIMESTAMPTZ     DEFAULT NOW()
);

-- ivfflat 索引：lists = sqrt(行数)，几千行设 lists=100
CREATE INDEX idx_embedding_ivfflat
    ON knowledge_embedding
    USING ivfflat (embedding vector_cosine_ops)
    WITH (lists = 100);

COMMENT ON TABLE knowledge_embedding IS '知识库向量存储';
COMMENT ON COLUMN knowledge_embedding.embedding IS '1536 维嵌入向量';

-- ============================================
-- 3. 插入向量数据
-- ============================================
INSERT INTO knowledge_embedding (chunk_id, content, embedding) VALUES
(1, 'Hify 是一个基于 Spring Boot 的内部 AI Agent 平台，支持多轮对话和 RAG 知识库。',
 ARRAY[0.001, 0.002, 0.003, 0.004, 0.005, 0.006, 0.007, 0.008]::vector[]::vector(1536)),

(2, 'pgvector 是 PostgreSQL 的向量相似度搜索扩展，支持 ivfflat 和 hnsw 索引。',
 ARRAY[0.01, 0.02, 0.03, 0.04, 0.05, 0.06, 0.07, 0.08]::vector[]::vector(1536)),

(3, 'MySQL 是一款广泛使用的关系型数据库管理系统，适用于结构化数据存储。',
 ARRAY[0.1, 0.2, 0.3, 0.4, 0.5, 0.6, 0.7, 0.8]::vector[]::vector(1536));

-- 说明：上面的向量只有前 8 维有值，后面全是 0。
-- 真实场景请用 OpenAI API / Ollama 生成 1536 维向量。
-- 维度必须对齐：插入时 VECTOR(1536) 与索引 VECTOR(1536) 必须一致。

-- ============================================
-- 4. 相似度查询（核心操作）
-- ============================================

-- 4.1 用向量查最相似的 3 条（余弦距离）
--     <=>   = 余弦距离（越小越相似）
--     也可以用 <#>（内积）或 <->（L2 距离）
SELECT chunk_id, content,
       embedding <=> ARRAY[0.009, 0.019, 0.029, 0.039, 0.049, 0.059, 0.069, 0.079]::vector AS distance
FROM knowledge_embedding
ORDER BY embedding <=> ARRAY[0.009, 0.019, 0.029, 0.039, 0.049, 0.059, 0.069, 0.079]::vector
LIMIT 3;

-- 4.2 只返回相似度阈值以上的结果
SELECT chunk_id, content,
       1 - (embedding <=> ARRAY[0.009, 0.019, 0.029, 0.039, 0.049, 0.059, 0.069, 0.079]::vector) AS similarity
FROM knowledge_embedding
WHERE embedding <=> ARRAY[0.009, 0.019, 0.029, 0.039, 0.049, 0.059, 0.069, 0.079]::vector < 0.5
ORDER BY similarity DESC
LIMIT 3;

-- ============================================
-- 5. psql 中执行
-- ============================================
-- docker exec pgvector psql -U hify -d hify -f /path/to/this/file.sql
