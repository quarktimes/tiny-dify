package com.dify.modules.provider.controller;

import com.dify.common.web.Result;
import com.dify.modules.provider.service.ProviderService;
import com.dify.modules.provider.dto.ModelOptionVo;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/models")
@RequiredArgsConstructor
public class ModelController {

    private final ProviderService providerService;

    @GetMapping
    public Result<List<ModelOptionVo>> listModels() {
        return Result.ok(providerService.listAllModels());
    }
}
