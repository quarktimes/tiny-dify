-- ============================================================
-- Hify Schema
-- MySQL 8.x | utf8mb4 | utf8mb4_unicode_ci
-- ============================================================

CREATE DATABASE IF NOT EXISTS hify DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE hify;

-- ============================================================
-- 模型提供商
-- ============================================================
CREATE TABLE t_provider (
    id             BIGINT          NOT NULL AUTO_INCREMENT,
    name           VARCHAR(100)    NOT NULL COMMENT '显示名称',
    provider_type  VARCHAR(50)     NOT NULL COMMENT '类型: openai/claude/gemini/ollama',
    api_base       VARCHAR(500)    DEFAULT '' COMMENT 'API 地址',
    api_key        VARCHAR(500)    DEFAULT '' COMMENT '密钥（加密存储）',
    models         TEXT            COMMENT '可用模型列表（JSON）',
    is_enabled     TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '启用状态',
    sort_order     INT             NOT NULL DEFAULT 0 COMMENT '排序号',
    created_at     DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at     DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted        TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    INDEX idx_type_deleted (provider_type, deleted),
    INDEX idx_enabled_sort (is_enabled, deleted, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='模型提供商';

-- ============================================================
-- 模型配置
-- ============================================================
CREATE TABLE t_model_config (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    provider_id     BIGINT          NOT NULL COMMENT '关联 t_provider.id',
    model_name      VARCHAR(100)    NOT NULL COMMENT '模型名',
    context_window  INT             NOT NULL DEFAULT 0 COMMENT '上下文窗口大小',
    max_output      INT             NOT NULL DEFAULT 0 COMMENT '最大输出 token 数',
    is_enabled      TINYINT(1)      NOT NULL DEFAULT 1,
    sort_order      INT             NOT NULL DEFAULT 0,
    created_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted         TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    INDEX idx_provider_deleted (provider_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='模型配置';

-- ============================================================
-- Agent 配置
-- ============================================================
CREATE TABLE t_agent (
    id             BIGINT          NOT NULL AUTO_INCREMENT,
    name           VARCHAR(200)    NOT NULL COMMENT 'Agent 名称',
    description    VARCHAR(500)    DEFAULT '' COMMENT '描述',
    system_prompt  MEDIUMTEXT      COMMENT '系统提示词',
    model_config_id BIGINT         DEFAULT NULL COMMENT '关联 t_llm_model.id',
    provider_id    BIGINT          NOT NULL COMMENT '关联 t_provider.id（冗余，从 model 同步）',
    model_name     VARCHAR(100)    NOT NULL COMMENT '绑定的模型名（冗余，从 model 同步）',
    temperature    DECIMAL(3,2)    DEFAULT 0.70 COMMENT '温度参数',
    max_tokens     INT             DEFAULT 2048 COMMENT '最大输出 token 数',
    max_context_turns INT          DEFAULT 20 COMMENT '最大上下文轮数',
    top_p          DECIMAL(3,2)    DEFAULT 1.00 COMMENT '核采样参数',
    is_enabled     TINYINT(1)      NOT NULL DEFAULT 1,
    sort_order     INT             NOT NULL DEFAULT 0,
    created_at     DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at     DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted        TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    INDEX idx_provider_deleted (provider_id, deleted),
    INDEX idx_enabled_sort (is_enabled, deleted, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Agent 配置';

-- ============================================================
-- Agent 多工具绑定（agent ↔ mcp_tool 多对多）
-- ============================================================
CREATE TABLE agent_tool (
    id          BIGINT          NOT NULL AUTO_INCREMENT,
    agent_id    BIGINT          NOT NULL COMMENT '关联 t_agent.id',
    tool_id     BIGINT          NOT NULL COMMENT '关联 t_mcp_tool.id',
    created_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_agent_tool (agent_id, tool_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Agent 工具绑定';

-- ============================================================
-- MCP 服务器
-- ============================================================
CREATE TABLE t_mcp_server (
    id             BIGINT          NOT NULL AUTO_INCREMENT,
    name           VARCHAR(200)    NOT NULL COMMENT '服务器名称',
    description    VARCHAR(500)    DEFAULT '' COMMENT '描述',
    protocol       VARCHAR(20)     NOT NULL COMMENT '协议: sse/stdio',
    url            VARCHAR(500)    DEFAULT '' COMMENT '服务地址',
    config         TEXT            COMMENT '额外配置（JSON）',
    is_enabled     TINYINT(1)      NOT NULL DEFAULT 1,
    created_at     DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at     DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted        TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    INDEX idx_enabled_deleted (is_enabled, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='MCP 服务器';

-- ============================================================
-- MCP 工具表（由连通性测试自动同步）
-- ============================================================
CREATE TABLE t_mcp_tool (
    id             BIGINT          NOT NULL AUTO_INCREMENT,
    mcp_server_id  BIGINT          NOT NULL COMMENT '关联 t_mcp_server.id',
    name           VARCHAR(200)    NOT NULL COMMENT '工具名称',
    description    VARCHAR(500)    DEFAULT '' COMMENT '工具描述',
    input_schema   MEDIUMTEXT      COMMENT '输入参数 JSON Schema',
    created_at     DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at     DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted        TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    INDEX idx_server_deleted (mcp_server_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='MCP 工具';

-- ============================================================
-- 对话会话
-- ============================================================
CREATE TABLE t_chat_session (
    id             BIGINT          NOT NULL AUTO_INCREMENT,
    title          VARCHAR(200)    DEFAULT '' COMMENT '对话标题',
    agent_id       BIGINT          DEFAULT NULL COMMENT '关联 t_agent.id',
    summary        MEDIUMTEXT      COMMENT '对话摘要',
    status         TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '0-活跃 1-归档',
    created_at     DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at     DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted        TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    INDEX idx_agent_created (agent_id, deleted, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='对话会话';

-- ============================================================
-- 对话消息
-- ============================================================
CREATE TABLE t_chat_message (
    id             BIGINT          NOT NULL AUTO_INCREMENT,
    session_id     BIGINT          NOT NULL COMMENT '关联 t_chat_session.id',
    role           VARCHAR(20)     NOT NULL COMMENT '角色: user/assistant/system/tool',
    content        MEDIUMTEXT      NOT NULL COMMENT '消息内容',
    tokens         INT             NOT NULL DEFAULT 0 COMMENT 'token 数',
    model_name     VARCHAR(100)    DEFAULT '' COMMENT '使用的模型名',
    latency_ms     INT             NOT NULL DEFAULT 0 COMMENT '响应耗时（毫秒）',
    status         TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '0-正常 1-中断',
    created_at     DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at     DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted        TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    INDEX idx_session_created (session_id, deleted, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='对话消息';
