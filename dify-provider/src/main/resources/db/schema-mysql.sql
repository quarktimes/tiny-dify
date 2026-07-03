-- ============================================
-- Provider 模块数据模型
-- ============================================

-- 供应商配置表
-- 每种供应商类型的 auth_config 结构：
--
-- OPENAI / DEEPSEEK / 任何 OpenAI 兼容系：
--   {"api_key": "sk-xxx"}
--   {"api_key": "sk-xxx", "organization": "org-xxx"}
--
-- CLAUDE:
--   {"api_key": "sk-ant-xxx", "api_version": "2023-06-01"}
--
-- GEMINI:
--   {"api_key": "xxx"}
--
-- AZURE_OPENAI:
--   {"api_key": "xxx", "api_version": "2024-02-15-preview"}
--
-- OLLAMA:
--   {}   （本地服务，无需认证）

CREATE TABLE IF NOT EXISTS t_llm_provider (
    id                  BIGINT          NOT NULL AUTO_INCREMENT,
    name                VARCHAR(100)    NOT NULL COMMENT '显示名称，如 OpenAI GPT-4o',
    provider_type       VARCHAR(30)     NOT NULL COMMENT '供应商类型：OPENAI / CLAUDE / GEMINI / OLLAMA / DEEPSEEK / AZURE_OPENAI',
    base_url            VARCHAR(500)    NOT NULL DEFAULT '' COMMENT 'API 基础地址',
    auth_config         JSON            NOT NULL COMMENT '认证配置（JSON），不同 provider_type 结构不同',
    extra_config        JSON            DEFAULT NULL COMMENT '扩展配置（JSON），存放供应商特有参数',

    -- 排序 & 开关
    sort_order          INT             NOT NULL DEFAULT 0,
    enabled             TINYINT(1)      NOT NULL DEFAULT 1,

    -- 通用字段
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT(1)      NOT NULL DEFAULT 0,

    PRIMARY KEY (id),
    INDEX idx_provider_type (provider_type, deleted),
    INDEX idx_enabled (enabled, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='LLM 供应商配置';


-- 模型表
-- 一个供应商下有多个模型，如 OpenAI 下有 gpt-4o / gpt-4o-mini / o3 等

CREATE TABLE IF NOT EXISTS t_llm_model (
    id                  BIGINT          NOT NULL AUTO_INCREMENT,
    provider_id         BIGINT          NOT NULL COMMENT '关联 t_llm_provider.id',
    model_code          VARCHAR(100)    NOT NULL COMMENT 'API 使用的模型标识，如 gpt-4o / claude-sonnet-4-20250514',
    display_name        VARCHAR(200)    NOT NULL COMMENT '显示名称',

    -- 模型元信息
    model_type          VARCHAR(30)     NOT NULL DEFAULT 'CHAT' COMMENT 'CHAT / EMBEDDING / IMAGE',
    context_window      INT             NOT NULL DEFAULT 0 COMMENT '上下文窗口大小（token）',
    max_output          INT             NOT NULL DEFAULT 0 COMMENT '最大输出 token 数',

    -- 能力标识
    capabilities        JSON            DEFAULT NULL COMMENT '能力标识列表，如 ["STREAMING","FUNCTION_CALLING","VISION"]',

    -- 状态 & 排序
    enabled             TINYINT(1)      NOT NULL DEFAULT 1,
    sort_order          INT             NOT NULL DEFAULT 0,

    -- 通用字段
    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted             TINYINT(1)      NOT NULL DEFAULT 0,

    PRIMARY KEY (id),
    INDEX idx_provider (provider_id, deleted),
    INDEX idx_model_code (model_code, deleted),
    INDEX idx_model_type (model_type, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='LLM 模型';

-- 确保每个供应商下独有模型标识唯一（排除逻辑删除）
CREATE UNIQUE INDEX uk_provider_model ON t_llm_model(provider_id, model_code) WHERE deleted = 0;


-- 供应商健康状态表（独立表，高频写不影响 provider 配置）
-- provider 逻辑删除时 health 记录保留，不做 CASCADE

CREATE TABLE IF NOT EXISTS t_provider_health (
    id                  BIGINT          NOT NULL AUTO_INCREMENT,
    provider_id         BIGINT          NOT NULL COMMENT '关联 t_llm_provider.id',

    status              VARCHAR(20)     NOT NULL DEFAULT 'UNKNOWN' COMMENT 'UP / DOWN / DEGRADED / UNKNOWN',
    last_check_at       DATETIME(3)     DEFAULT NULL COMMENT '最近一次探测时间',
    last_success_at     DATETIME(3)     DEFAULT NULL COMMENT '最近一次成功响应时间',
    fail_count          INT             NOT NULL DEFAULT 0 COMMENT '连续失败次数',
    latency_ms          INT             DEFAULT NULL COMMENT '最近一次延迟（ms）',
    error_message       VARCHAR(500)    DEFAULT NULL COMMENT '最近一次失败原因',

    created_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),

    PRIMARY KEY (id),
    UNIQUE INDEX idx_provider_health_provider (provider_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='供应商健康状态';
