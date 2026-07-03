package com.dify.modules.knowledge.config;

import com.pgvector.PGvector;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Connection;

/**
 * pgvector 数据源配置。
 * <p>
 * 注意：不暴露 DataSource 为 Spring Bean（否则会覆盖主 MySQL 数据源），
 * 只在内部创建后注入 JdbcTemplate。
 */
@Configuration
public class PgVectorConfig {

    @Bean("pgvectorJdbcTemplate")
    public JdbcTemplate pgvectorJdbcTemplate() {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:postgresql://localhost:5432/hify");
        config.setUsername("hify");
        config.setPassword("hify123");
        config.setDriverClassName("org.postgresql.Driver");
        config.setMaximumPoolSize(5);
        config.setConnectionTimeout(3000);
        config.setPoolName("pgvector-pool");
        HikariDataSource ds = new HikariDataSource(config);
        try (Connection conn = ds.getConnection()) {
            PGvector.addVectorType(conn);
        } catch (Exception e) {
            throw new RuntimeException("Failed to register pgvector type", e);
        }
        return new JdbcTemplate(ds);
    }
}
