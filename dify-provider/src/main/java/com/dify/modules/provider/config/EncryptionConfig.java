package com.dify.modules.provider.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EncryptionConfig {

    @Value("${dify.encryption.key}")
    private String encryptionKey;

    @PostConstruct
    public void init() {
        System.setProperty("dify.encryption.key", encryptionKey);
    }
}
