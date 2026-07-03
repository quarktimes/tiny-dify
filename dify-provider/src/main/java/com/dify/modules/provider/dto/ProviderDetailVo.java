package com.dify.modules.provider.dto;

import com.dify.modules.provider.entity.LlmModelPo;
import com.dify.modules.provider.entity.LlmProviderPo;
import com.dify.modules.provider.entity.ProviderHealthPo;
import lombok.Data;

import java.util.List;

@Data
public class ProviderDetailVo {

    private LlmProviderPo provider;

    private List<LlmModelPo> models;

    private ProviderHealthPo health;
}
