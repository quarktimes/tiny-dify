-- ============================================
-- RAG 知识库 — pgvector 表
-- ============================================

CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS knowledge_embedding (
    id                BIGSERIAL       PRIMARY KEY,
    document_id       BIGINT          NOT NULL,               -- → t_knowledge_document.id
    knowledge_base_id BIGINT          NOT NULL DEFAULT 0,     -- → t_knowledge_base.id（冗余加速检索）
    chunk_index       INT             NOT NULL,               -- 块序号
    content           TEXT            NOT NULL,
    token_count       INT             NOT NULL DEFAULT 0,
    embedding         VECTOR(768)    NOT NULL,                -- nomic-embed-text
    deleted           INT             NOT NULL DEFAULT 0,      -- 逻辑删除
    created_at        TIMESTAMPTZ     DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_embedding_ivfflat
    ON knowledge_embedding
    USING ivfflat (embedding vector_cosine_ops)
    WITH (lists = 100);

CREATE INDEX IF NOT EXISTS idx_ke_document_id
    ON knowledge_embedding (document_id);
