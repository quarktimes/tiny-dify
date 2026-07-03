package com.dify.modules.provider.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dify.common.exception.BizException;
import com.dify.common.exception.ErrorCode;
import com.dify.common.web.PageHelper;
import com.dify.common.web.PageResult;
import com.dify.modules.provider.service.adapter.ProviderAdapter;
import com.dify.modules.provider.service.ProviderService;
import com.dify.modules.provider.dto.*;
import com.dify.modules.provider.entity.*;
import com.dify.modules.provider.mapper.LlmModelMapper;
import com.dify.modules.provider.mapper.LlmProviderMapper;
import com.dify.modules.provider.mapper.ProviderHealthMapper;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@Transactional(rollbackFor = Exception.class)
public class ProviderServiceImpl implements ProviderService {

    private final LlmProviderMapper providerMapper;
    private final LlmModelMapper modelMapper;
    private final ProviderHealthMapper healthMapper;
    private final List<ProviderAdapter> adapters;
    private final OkHttpClient standardLlmClient;

    // adapter type → adapter instance 映射
    private Map<String, ProviderAdapter> adapterMap;

    public ProviderServiceImpl(LlmProviderMapper providerMapper,
                                LlmModelMapper modelMapper,
                                ProviderHealthMapper healthMapper,
                                List<ProviderAdapter> adapters,
                                @Qualifier("standardLlmClient") OkHttpClient standardLlmClient) {
        this.providerMapper = providerMapper;
        this.modelMapper = modelMapper;
        this.healthMapper = healthMapper;
        this.adapters = adapters;
        this.standardLlmClient = standardLlmClient;
        this.adapterMap = buildAdapterMap(adapters);
    }

    private static Map<String, ProviderAdapter> buildAdapterMap(List<ProviderAdapter> adapters) {
        return adapters.stream()
                .flatMap(a -> a.supportedTypes().stream().map(t -> Map.entry(t, a)))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a));
    }

    @Override
    @CacheEvict(cacheNames = "provider-cache", allEntries = true)
    public LlmProviderPo create(ProviderCreateRequest request) {
        checkNameUnique(null, request.getName());

        LlmProviderPo po = new LlmProviderPo();
        po.setName(request.getName());
        po.setProviderType(request.getType());
        po.setBaseUrl(request.getBaseUrl());
        po.setAuthConfig(request.getAuthConfig());
        po.setExtraConfig(request.getExtraConfig());
        po.setSortOrder(request.getSortOrder() != null ? request.getSortOrder() : 0);
        po.setEnabled(request.getEnabled() != null ? request.getEnabled() : true);
        providerMapper.insert(po);

        ProviderHealthPo health = new ProviderHealthPo();
        health.setProviderId(po.getId());
        health.setStatus(HealthStatus.UNKNOWN);
        healthMapper.insert(health);

        return po;
    }

    @Override
    @CacheEvict(cacheNames = "provider-cache", allEntries = true, beforeInvocation = true)
    public LlmProviderPo update(Long id, ProviderUpdateRequest request) {
        LlmProviderPo po = providerMapper.selectById(id);
        if (po == null) {
            throw new BizException(ErrorCode.PROVIDER_NOT_FOUND);
        }

        if (request.getName() != null) {
            checkNameUnique(id, request.getName());
            po.setName(request.getName());
        }
        if (request.getType() != null) po.setProviderType(request.getType());
        if (request.getBaseUrl() != null) po.setBaseUrl(request.getBaseUrl());
        if (request.getAuthConfig() != null) po.setAuthConfig(request.getAuthConfig());
        if (request.getExtraConfig() != null) po.setExtraConfig(request.getExtraConfig());
        if (request.getSortOrder() != null) po.setSortOrder(request.getSortOrder());
        if (request.getEnabled() != null) po.setEnabled(request.getEnabled());

        providerMapper.updateById(po);
        return po;
    }

    @Override
    @CacheEvict(cacheNames = "provider-cache", allEntries = true)
    public void delete(Long id) {
        LlmProviderPo po = providerMapper.selectById(id);
        if (po == null) {
            throw new BizException(ErrorCode.PROVIDER_NOT_FOUND);
        }
        providerMapper.deleteById(id);
    }

    @Override
    @Cacheable(cacheNames = "provider-cache", key = "'provider:' + #id")
    public LlmProviderPo getById(Long id) {
        LlmProviderPo po = providerMapper.selectById(id);
        if (po == null) {
            throw new BizException(ErrorCode.PROVIDER_NOT_FOUND);
        }
        return po;
    }

    @Override
    @Cacheable(cacheNames = "provider-cache", key = "'detail:' + #id")
    public ProviderDetailVo getDetail(Long id) {
        LlmProviderPo provider = providerMapper.selectById(id);
        if (provider == null) {
            throw new BizException(ErrorCode.PROVIDER_NOT_FOUND);
        }

        List<LlmModelPo> models = modelMapper.selectList(
                Wrappers.<LlmModelPo>lambdaQuery().eq(LlmModelPo::getProviderId, id));

        ProviderHealthPo health = healthMapper.selectOne(
                Wrappers.<ProviderHealthPo>lambdaQuery().eq(ProviderHealthPo::getProviderId, id));

        ProviderDetailVo vo = new ProviderDetailVo();
        vo.setProvider(provider);
        vo.setModels(models != null ? models : Collections.emptyList());
        vo.setHealth(health);
        return vo;
    }

    @Override
    public PageResult<ProviderListVo> list(ProviderListQuery query) {
        Page<LlmProviderPo> page = PageHelper.toPage(query.getPage(), query.getSize());

        var wrapper = Wrappers.<LlmProviderPo>lambdaQuery()
                .eq(query.getProviderType() != null, LlmProviderPo::getProviderType, query.getProviderType())
                .eq(query.getEnabled() != null, LlmProviderPo::getEnabled, query.getEnabled())
                .orderByAsc(LlmProviderPo::getSortOrder);

        IPage<LlmProviderPo> result = providerMapper.selectPage(page, wrapper);
        List<LlmProviderPo> records = result.getRecords();

        if (records.isEmpty()) {
            return PageResult.ok(Collections.emptyList(), 0L, (int) result.getCurrent(), (int) result.getSize());
        }

        List<Long> ids = records.stream().map(LlmProviderPo::getId).collect(Collectors.toList());

        Map<Long, ProviderHealthPo> healthMap = healthMapper.selectList(
                Wrappers.<ProviderHealthPo>lambdaQuery().in(ProviderHealthPo::getProviderId, ids))
                .stream().collect(Collectors.toMap(ProviderHealthPo::getProviderId, Function.identity(), (a, b) -> a));

        Map<Long, Long> modelCountMap = modelMapper.selectList(
                Wrappers.<LlmModelPo>lambdaQuery()
                        .in(LlmModelPo::getProviderId, ids)
                        .eq(LlmModelPo::getEnabled, true))
                .stream().collect(Collectors.groupingBy(LlmModelPo::getProviderId, Collectors.counting()));

        List<ProviderListVo> vos = records.stream().map(po -> {
            ProviderListVo vo = new ProviderListVo();
            vo.setId(po.getId());
            vo.setName(po.getName());
            vo.setProviderType(po.getProviderType());
            vo.setBaseUrl(po.getBaseUrl());
            vo.setEnabled(po.getEnabled());
            vo.setSortOrder(po.getSortOrder());
            vo.setCreatedAt(po.getCreatedAt());

            ProviderHealthPo health = healthMap.get(po.getId());
            if (health != null) {
                vo.setHealthStatus(health.getStatus().name());
                vo.setLatencyMs(health.getLatencyMs());
                vo.setFailCount(health.getFailCount());
                vo.setErrorMessage(health.getErrorMessage());
            }

            Long cnt = modelCountMap.get(po.getId());
            vo.setModelCount(cnt != null ? cnt.intValue() : 0);

            return vo;
        }).collect(Collectors.toList());

        return PageResult.ok(vos, result.getTotal(), (int) result.getCurrent(), (int) result.getSize());
    }

    @Override
    public Map<Long, String> getProviderNameMap(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        return providerMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(LlmProviderPo::getId, LlmProviderPo::getName, (a, b) -> a));
    }

    @Override
    @Cacheable(cacheNames = "model-list-cache", key = "'all-models'")
    public List<ModelOptionVo> listAllModels() {
        // 查询所有已启用的 Provider
        List<LlmProviderPo> providers = providerMapper.selectList(
                Wrappers.<LlmProviderPo>lambdaQuery()
                        .eq(LlmProviderPo::getEnabled, true)
                        .orderByAsc(LlmProviderPo::getSortOrder));

        if (providers.isEmpty()) {
            return Collections.emptyList();
        }

        List<ModelOptionVo> result = new ArrayList<>();
        for (LlmProviderPo provider : providers) {
            ProviderAdapter adapter = adapterMap.get(provider.getProviderType().name());
            if (adapter == null) {
                log.warn("[models] 未找到 ProviderType={} 的适配器，跳过 providerId={}",
                        provider.getProviderType(), provider.getId());
                continue;
            }

            List<String> modelIds;
            try {
                modelIds = adapter.listModels(provider, standardLlmClient);
            } catch (Exception e) {
                log.warn("[models] 从 provider={} 拉取模型列表失败", provider.getName(), e);
                continue;
            }

            for (String modelId : modelIds) {
                ModelOptionVo vo = new ModelOptionVo();
                vo.setProviderId(provider.getId());
                vo.setProviderName(provider.getName());
                vo.setModelCode(modelId);
                vo.setDisplayName(modelId);     // 暂无详细展示名，复用 modelId
                result.add(vo);
            }
        }
        return result;
    }

    private void checkNameUnique(Long excludeId, String name) {
        var wrapper = Wrappers.<LlmProviderPo>lambdaQuery()
                .eq(LlmProviderPo::getName, name);
        if (excludeId != null) {
            wrapper.ne(LlmProviderPo::getId, excludeId);
        }
        if (providerMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.ALREADY_EXISTS, "供应商名称已存在");
        }
    }
}
