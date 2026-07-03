package com.dify.modules.provider.entity;

/**
 * 模型能力标识。
 * 存储在 t_llm_model.capabilities JSON 数组中。
 */
public enum ModelCapability {
    STREAMING,
    FUNCTION_CALLING,
    VISION,
    THINKING,
    JSON_MODE,
    PROMPT_CACHING
}
