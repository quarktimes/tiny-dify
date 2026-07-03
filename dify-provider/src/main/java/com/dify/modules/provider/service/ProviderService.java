package com.dify.modules.provider.service;

import com.dify.common.web.PageResult;
import com.dify.modules.provider.dto.*;
import com.dify.modules.provider.entity.LlmProviderPo;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface ProviderService {

    LlmProviderPo create(ProviderCreateRequest request);

    LlmProviderPo update(Long id, ProviderUpdateRequest request);

    void delete(Long id);

    LlmProviderPo getById(Long id);

    ProviderDetailVo getDetail(Long id);

    PageResult<ProviderListVo> list(ProviderListQuery query);

    /** 跨模块调用：批量查询供应商，返回 id → name 映射 */
    Map<Long, String> getProviderNameMap(Collection<Long> ids);

    /**
     * 从所有已启用的 Provider 动态拉取模型列表，供 Agent 表单下拉使用。
     * 每次调用都会真实请求各 Provider API（结果由上层缓存），不读 t_llm_model 表。
     */
    List<ModelOptionVo> listAllModels();
}
