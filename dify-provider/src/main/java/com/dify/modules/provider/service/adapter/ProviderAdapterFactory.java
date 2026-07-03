package com.dify.modules.provider.service.adapter;

import com.dify.common.exception.BizException;
import com.dify.common.exception.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Provider 适配器工厂。
 * <p>
 * Spring 自动注入所有 ProviderAdapter，按 supportedTypes() 建立索引。
 * 工作流执行器等内部组件通过此工厂获取适配器，无需从外部传入。
 */
@Component
public class ProviderAdapterFactory {

    private final Map<String, ProviderAdapter> adapterMap;

    public ProviderAdapterFactory(List<ProviderAdapter> adapters) {
        this.adapterMap = new HashMap<>();
        for (ProviderAdapter adapter : adapters) {
            for (String type : adapter.supportedTypes()) {
                adapterMap.put(type.toUpperCase(), adapter);
            }
        }
    }

    /**
     * 根据供应商类型获取适配器。
     *
     * @param providerType 供应商类型，全大写，如 "OPENAI"、"DEEPSEEK"
     * @return ProviderAdapter
     * @throws BizException 未知类型时抛出
     */
    public ProviderAdapter getAdapter(String providerType) {
        ProviderAdapter adapter = adapterMap.get(providerType.toUpperCase());
        if (adapter == null) {
            throw new BizException(ErrorCode.PROVIDER_CONFIG_ERROR,
                    "不支持的供应商类型: " + providerType);
        }
        return adapter;
    }
}
