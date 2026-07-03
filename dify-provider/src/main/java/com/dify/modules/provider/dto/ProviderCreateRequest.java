package com.dify.modules.provider.dto;

import com.dify.modules.provider.entity.ProviderType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Map;

@Data
public class ProviderCreateRequest {

    @NotBlank(message = "供应商名称不能为空")
    private String name;

    @NotNull(message = "供应商类型不能为空")
    private ProviderType type;

    private String baseUrl;

    private Map<String, String> authConfig;

    private Map<String, String> extraConfig;

    private Integer sortOrder;

    private Boolean enabled;
}
