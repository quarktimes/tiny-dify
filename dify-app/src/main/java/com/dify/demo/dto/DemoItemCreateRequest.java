package com.dify.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DemoItemCreateRequest {

    @NotBlank(message = "名称不能为空")
    private String name;

    @NotNull(message = "状态不能为空")
    private Integer status;
}
