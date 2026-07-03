-- ============================================
-- RAG 知识库 — MySQL 表
-- ============================================

-- ─── 知识库 ───
CREATE TABLE IF NOT EXISTS t_knowledge_base (
    id          BIGINT          NOT NULL AUTO_INCREMENT,
    name        VARCHAR(100)    NOT NULL COMMENT '知识库名称',
    description VARCHAR(500)    DEFAULT '' COMMENT '描述',
    enabled     TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '是否启用',
    created_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted     TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ─── 上传文档 ───
CREATE TABLE IF NOT EXISTS t_knowledge_document (
    id                BIGINT          NOT NULL AUTO_INCREMENT,
    knowledge_base_id BIGINT          NOT NULL COMMENT '所属知识库',
    file_name         VARCHAR(255)    NOT NULL COMMENT '原始文件名',
    file_size         BIGINT          NOT NULL COMMENT '字节数',
    file_type         VARCHAR(20)     NOT NULL COMMENT 'pdf/txt/md',
    chunk_count       INT             NOT NULL DEFAULT 0 COMMENT '切分后的块数',
    status            VARCHAR(20)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/PROCESSING/DONE/FAILED',
    error_message     VARCHAR(500)    DEFAULT NULL COMMENT '失败原因',
    file_path         VARCHAR(500)    DEFAULT '' COMMENT '文件存储路径',
    created_at        DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at        DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted           TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_kb (knowledge_base_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ─── Agent ↔ 知识库关联 ───
CREATE TABLE IF NOT EXISTS t_agent_knowledge_base (
    id                BIGINT      NOT NULL AUTO_INCREMENT,
    agent_id          BIGINT      NOT NULL,
    knowledge_base_id BIGINT      NOT NULL,
    created_at        DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_agent_kb (agent_id, knowledge_base_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
