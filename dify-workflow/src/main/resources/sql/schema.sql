-- ========== 工作流模块 ==========

CREATE TABLE IF NOT EXISTS t_workflow (
    id          BIGINT          NOT NULL AUTO_INCREMENT,
    name        VARCHAR(100)    NOT NULL,
    description VARCHAR(500)    DEFAULT '',
    status      VARCHAR(20)     NOT NULL DEFAULT 'draft' COMMENT 'draft / published / disabled',
    created_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted     TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工作流';

CREATE TABLE IF NOT EXISTS t_workflow_node (
    id          BIGINT          NOT NULL AUTO_INCREMENT,
    workflow_id BIGINT          NOT NULL,
    name        VARCHAR(100)    NOT NULL,
    type        VARCHAR(30)     NOT NULL COMMENT 'start / end / llm / api_call / condition / knowledge_retrieval',
    config      JSON            NOT NULL COMMENT '节点配置，格式由 type 决定',
    sort_order  INT             NOT NULL DEFAULT 0,
    created_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted     TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_workflow (workflow_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工作流节点';

CREATE TABLE IF NOT EXISTS t_workflow_edge (
    id              BIGINT          NOT NULL AUTO_INCREMENT,
    workflow_id     BIGINT          NOT NULL,
    source_node_id  BIGINT          NOT NULL,
    target_node_id  BIGINT          NOT NULL,
    source_label    VARCHAR(50)     DEFAULT NULL COMMENT '条件分支标签，普通连线为 NULL',
    sort_order      INT             NOT NULL DEFAULT 0,
    created_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted         TINYINT(1)      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_workflow (workflow_id, source_node_id),
    KEY idx_target (workflow_id, target_node_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工作流连线';

-- ========== 工作流执行记录 ==========

CREATE TABLE IF NOT EXISTS t_workflow_run (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    workflow_id     BIGINT        NOT NULL,
    status          VARCHAR(20)   NOT NULL COMMENT 'RUNNING / SUCCESS / FAILED',
    input           MEDIUMTEXT,
    output          MEDIUMTEXT,
    error           VARCHAR(500),
    elapsed_ms      INT,
    created_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    finished_at     DATETIME(3),
    PRIMARY KEY (id),
    KEY idx_run_workflow (workflow_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工作流整次执行记录';

CREATE TABLE IF NOT EXISTS t_workflow_node_run (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    workflow_run_id BIGINT        NOT NULL,
    node_key        VARCHAR(64)   NOT NULL,
    node_type       VARCHAR(30)   NOT NULL,
    status          VARCHAR(20)   NOT NULL COMMENT 'RUNNING / SUCCESS / FAILED',
    outputs         JSON          COMMENT '节点执行完成后的上下文快照',
    error           VARCHAR(500),
    elapsed_ms      INT,
    created_at      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    finished_at     DATETIME(3),
    PRIMARY KEY (id),
    KEY idx_node_run_run_id (workflow_run_id),
    KEY idx_node_run_status (workflow_run_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工作流节点执行记录';
