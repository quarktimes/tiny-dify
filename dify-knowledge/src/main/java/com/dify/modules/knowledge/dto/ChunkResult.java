package com.dify.modules.knowledge.dto;

import lombok.Data;

@Data
public class ChunkResult {
    private Integer chunkIndex;
    private String content;
    private Integer tokenCount;
}
