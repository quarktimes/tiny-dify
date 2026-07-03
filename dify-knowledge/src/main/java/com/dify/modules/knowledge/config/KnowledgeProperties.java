package com.dify.modules.knowledge.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "hify.knowledge")
public class KnowledgeProperties {

    /** Embedding API 配置 */
    private Embedding embedding = new Embedding();
    /** 文档上传存储目录 */
    private String uploadDir = "./upload";

    @Data
    public static class Embedding {
        /** Embedding API base URL */
        private String baseUrl = "https://api.openai.com/v1";
        /** Embedding 模型名 */
        private String model = "text-embedding-3-small";
        /** API Key */
        private String apiKey = "";
    }
}
