package com.dify.modules.provider.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.dify.modules.provider.dto.ConnectionTestResult;
import com.dify.modules.provider.entity.HealthStatus;
import com.dify.modules.provider.entity.LlmProviderPo;
import com.dify.modules.provider.entity.ProviderHealthPo;
import com.dify.modules.provider.mapper.LlmProviderMapper;
import com.dify.modules.provider.mapper.ProviderHealthMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Slf4j
@Component
public class ProviderHealthCheckTask {

    private final LlmProviderMapper providerMapper;
    private final ProviderHealthMapper healthMapper;
    private final ProviderConnectionTestService connectionTestService;
    private final Executor asyncExecutor;

    public ProviderHealthCheckTask(
            LlmProviderMapper providerMapper,
            ProviderHealthMapper healthMapper,
            ProviderConnectionTestService connectionTestService,
            @Qualifier("asyncExecutor") Executor asyncExecutor) {
        this.providerMapper = providerMapper;
        this.healthMapper = healthMapper;
        this.connectionTestService = connectionTestService;
        this.asyncExecutor = asyncExecutor;
    }

    @Scheduled(fixedRate = 60_000)
    public void checkAllProviders() {
        List<LlmProviderPo> providers = providerMapper.selectList(
                Wrappers.<LlmProviderPo>lambdaQuery().eq(LlmProviderPo::getEnabled, true));

        if (providers.isEmpty()) {
            return;
        }

        log.info("[HealthCheck] starting check for {} providers", providers.size());
        for (LlmProviderPo provider : providers) {
            CompletableFuture.runAsync(() -> checkProvider(provider), asyncExecutor);
        }
    }

    private void checkProvider(LlmProviderPo provider) {
        try {
            ConnectionTestResult result = connectionTestService.test(provider);

            ProviderHealthPo health = healthMapper.selectOne(
                    Wrappers.<ProviderHealthPo>lambdaQuery()
                            .eq(ProviderHealthPo::getProviderId, provider.getId()));

            boolean isNew = false;
            if (health == null) {
                health = new ProviderHealthPo();
                health.setProviderId(provider.getId());
                isNew = true;
            }

            health.setLastCheckAt(LocalDateTime.now());
            health.setLatencyMs((int) result.getLatencyMs());

            if (result.isSuccess()) {
                health.setStatus(HealthStatus.UP);
                health.setLastSuccessAt(LocalDateTime.now());
                health.setFailCount(0);
                health.setErrorMessage(null);
            } else {
                health.setFailCount(health.getFailCount() == null ? 1 : health.getFailCount() + 1);
                health.setErrorMessage(result.getErrorMessage());

                if (health.getFailCount() >= 3) {
                    health.setStatus(HealthStatus.DOWN);
                } else {
                    health.setStatus(HealthStatus.DEGRADED);
                }
            }

            if (isNew) {
                healthMapper.insert(health);
            } else {
                healthMapper.updateById(health);
            }
        } catch (Exception e) {
            log.error("[HealthCheck] error checking provider {}: {}", provider.getId(), e.getMessage(), e);
        }
    }
}
