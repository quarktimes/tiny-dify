package com.dify.modules.provider.service.adapter.dto;

import lombok.Data;

/**
 * Token 用量统计。
 */
@Data
public class TokenUsage {

    /** 输入 token 数（prompt + 历史） */
    private int inputTokens;

    /** 输出 token 数（生成的回复） */
    private int outputTokens;

    public int totalTokens() {
        return inputTokens + outputTokens;
    }
}
