package com.dify.modules.provider.dto;

import com.dify.modules.provider.entity.ProviderType;
import lombok.Data;

import java.util.Map;

@Data
public class ProviderUpdateRequest {

    private String name;

    private ProviderType type;

    private String baseUrl;

    private Map<String, String> authConfig;

    private Map<String, String> extraConfig;

    private Integer sortOrder;

    private Boolean enabled;
}
