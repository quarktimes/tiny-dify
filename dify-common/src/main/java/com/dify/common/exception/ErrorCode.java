package com.dify.common.exception;

import lombok.Getter;

@Getter
public enum ErrorCode {

    // ========== 通用 (1xxx) ==========
    BAD_REQUEST(1000, "请求参数错误"),
    VALIDATION_FAILED(1001, "参数校验失败"),
    METHOD_NOT_ALLOWED(1002, "请求方法不支持"),
    MEDIA_TYPE_NOT_SUPPORTED(1003, "不支持的 Content-Type"),

    // ========== 认证授权 (2xxx) ==========
    UNAUTHORIZED(2000, "未登录或 Token 已过期"),
    FORBIDDEN(2001, "无权限访问"),

    // ========== 资源 (3xxx) ==========
    NOT_FOUND(3000, "资源不存在"),
    CONFLICT(3001, "资源冲突"),
    ALREADY_EXISTS(3002, "资源已存在"),
    DEPENDENCY_NOT_FOUND(3003, "依赖资源不存在"),
    PROVIDER_NOT_FOUND(3100, "供应商不存在或已禁用"),
    PROVIDER_CONFIG_ERROR(3101, "供应商配置错误"),
    PROVIDER_HEALTH_CHECK_FAILED(3102, "供应商连通性检查失败"),
    MODEL_NOT_FOUND(3200, "模型不存在或已禁用"),

    // ========== Agent (33xx) ==========
    AGENT_NOT_FOUND(3300, "Agent 不存在或已禁用"),

    // ========== 限流熔断 (4xxx) ==========
    RATE_LIMITED(4000, "请求频率过高，请稍后重试"),
    CIRCUIT_BREAKER_OPEN(4001, "服务暂时不可用，请稍后重试"),
    LLM_SERVICE_UNAVAILABLE(4002, "LLM 服务暂时不可用"),
    FALLBACK_FAILED(4003, "所有备用服务均不可用"),

    // ========== 系统内部 (5xxx) ==========
    INTERNAL_ERROR(5000, "系统内部错误"),
    SERVICE_UNAVAILABLE(5001, "服务暂时不可用"),
    THREAD_POOL_EXHAUSTED(5002, "系统繁忙，请稍后重试"),
    DB_ERROR(5003, "数据库操作失败"),
    CACHE_ERROR(5004, "缓存操作失败"),
    VECTOR_DB_ERROR(5005, "向量数据库操作失败"),

    // ========== MCP (36xx) ==========
    MCP_SERVER_NOT_FOUND(3600, "MCP Server不存在或已禁用"),
    MCP_SERVER_CONNECT_FAILED(3601, "MCP Server连接失败"),
    MCP_TOOL_CALL_FAILED(3602, "MCP工具调用失败"),
    MCP_TOOL_IN_USE(3603, "该MCP Server下有工具已被Agent绑定，无法删除"),
    ;

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
