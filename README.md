# tiny-dify

简化版内部 AI Agent 平台，基于 Dify 思路设计，1 人开发、20-50 人内部使用。

## 技术栈

| 层 | 技术 |
|---|------|
| 后端 | Spring Boot 3.2 + MyBatis-Plus + Java 17 |
| 前端 | Vue 3 + Vite + TypeScript |
| 数据库 | MySQL 8.x + Redis + PostgreSQL (pgvector) |
| LLM | OkHttp + Resilience4j (熔断/重试/Fallback) |

## 功能模块

| 模块 | 说明 |
|------|------|
| 模型管理 | 管理 OpenAI / Claude / Gemini / Ollama 等 LLM 提供商，支持连通性测试 |
| Agent 配置 | 配置 Agent 名称、系统提示词、绑定模型、知识库和 MCP 工具 |
| 对话引擎 | 多轮对话、历史记录、SSE 流式响应、工具调用 |
| 知识库 RAG | 文档上传 → 异步向量化 → pgvector 余弦搜索 → 注入 LLM 上下文 |
| 工作流 | 顺序节点执行：开始 → LLM → 条件分支 → 工具调用 → 结束 |
| MCP 工具 | 接入外部 MCP Server，供 Agent 和工作流调用 |

## 快速开始

### 环境要求

- JDK 17+
- Maven 3.8+
- MySQL 8.x
- Redis
- PostgreSQL + pgvector 扩展
- Node.js 18+ (前端)

### 启动

```bash
# 一键启动（MySQL + Redis 需已运行）
make start

# 或分步操作
make build          # 构建前后端
make start          # 启动服务
make stop           # 停止服务
make clean          # 清理构建产物
```

后端端口 `8080`，前端端口 `3000`。健康检查：`http://localhost:8080/api/v1/health`

### 数据库初始化

```bash
# MySQL 表结构
mysql -u root -p hify < dify-app/src/main/resources/db/schema.sql
mysql -u root -p hify < dify-provider/src/main/resources/db/schema-mysql.sql

# pgvector 索引
psql -U postgres -d hify < dify-knowledge/src/main/resources/ddl-pgvector.sql
```

## 项目结构

```
Dify/
├── pom.xml                  # 根 POM（多模块管理）
├── dify-common/             # 公共基础设施（配置、异常、工具类）
├── dify-provider/           # LLM 提供商管理
├── dify-agent/              # Agent 配置
├── dify-chat/               # 对话引擎 + SSE 流式
├── dify-knowledge/          # 知识库 RAG（pgvector）
├── dify-workflow/           # 工作流引擎
├── dify-mcp/                # MCP 客户端
├── dify-app/                # Spring Boot 启动入口
├── dify-web/                # Vue 3 前端
├── dify-mcp-refund/         # 退款 MCP Server（独立应用）
├── start.sh / stop.sh       # 启动/停止脚本
└── Makefile                 # 构建/打包
```

### 后端包结构（Spring Boot 标准）

```
modules/{module}/
├── controller/       # @RestController
│   └── dto/          # HTTP 专用 DTO（按需）
├── service/          # 业务接口
│   ├── impl/         # @Service 实现
│   ├── adapter/      # 外部适配器（LLM Provider）
│   └── engine/       # 执行引擎（工作流）
├── dto/              # 跨层数据载体
├── entity/           # MyBatis-Plus PO 类
├── mapper/           # MyBatis Mapper 接口
├── config/           # 模块级配置
├── handler/          # MyBatis TypeHandler
└── repository/       # 非 MyBatis 数据访问（pgvector）
```

## 配置

核心配置在 `dify-app/src/main/resources/application.yml`：

- 数据库连接、Redis 连接
- LLM 提供商 API Key（通过管理界面配置）
- 向量嵌入模型（默认 Ollama `nomic-embed-text`）
- 熔断器参数（Resilience4j）

生产环境请修改 `dify.encryption.key` 和数据库密码。

## LLM 调用架构

```
用户消息 → ChatController → ChatServiceImpl
    ├── 工作流路径 → WorkflowExecutionEngine → 多节点顺序执行
    └── 直连路径 → ProviderAdapter → OkHttp → LLM API
                        ↑
            熔断/重试/Fallback (Resilience4j)
```

支持 OpenAI、Claude、Gemini、Ollama 协议，故障时自动 Fallback 路由。

## 开发

```bash
# 仅编译后端
mvn compile

# 打包
mvn clean package -DskipTests

# 启动前端开发服务器
cd dify-web && npm run dev
```

详细开发规范见 [CLAUDE.md](CLAUDE.md)。
