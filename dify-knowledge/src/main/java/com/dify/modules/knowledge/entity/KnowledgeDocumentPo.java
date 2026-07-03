package com.dify.modules.knowledge.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.dify.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("t_knowledge_document")
public class KnowledgeDocumentPo extends BaseEntity {
    private Long knowledgeBaseId;
    private String fileName;
    private Long fileSize;
    private String fileType;
    private Integer chunkCount;
    /** PENDING / PROCESSING / DONE / FAILED */
    private String status;
    private String errorMessage;
    private String filePath;
}
