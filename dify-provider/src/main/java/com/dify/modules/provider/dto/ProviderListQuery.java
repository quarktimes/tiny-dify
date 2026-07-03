package com.dify.modules.provider.dto;

import com.dify.modules.provider.entity.ProviderType;
import lombok.Data;

@Data
public class ProviderListQuery {

    private ProviderType providerType;

    private Boolean enabled;

    private Integer page = 1;

    private Integer size = 20;
}
