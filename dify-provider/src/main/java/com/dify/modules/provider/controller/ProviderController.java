package com.dify.modules.provider.controller;

import com.dify.common.exception.BizException;
import com.dify.common.exception.ErrorCode;
import com.dify.common.web.PageResult;
import com.dify.common.web.Result;
import com.dify.modules.provider.service.ProviderService;
import com.dify.modules.provider.dto.*;
import com.dify.modules.provider.service.ProviderConnectionTestService;
import com.dify.modules.provider.entity.LlmProviderPo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/providers")
@RequiredArgsConstructor
public class ProviderController {

    private final ProviderService providerService;
    private final ProviderConnectionTestService connectionTestService;

    @PostMapping
    public Result<LlmProviderPo> create(@Valid @RequestBody ProviderCreateRequest request) {
        LlmProviderPo po = providerService.create(request);
        return Result.ok(po);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        providerService.delete(id);
        return Result.ok();
    }

    @PutMapping("/{id}")
    public Result<LlmProviderPo> update(@PathVariable Long id,
                                        @Valid @RequestBody ProviderUpdateRequest request) {
        LlmProviderPo po = providerService.update(id, request);
        return Result.ok(po);
    }

    @GetMapping("/{id}")
    public Result<ProviderDetailVo> getDetail(@PathVariable Long id) {
        ProviderDetailVo vo = providerService.getDetail(id);
        return Result.ok(vo);
    }

    @GetMapping
    public PageResult<ProviderListVo> list(@Valid ProviderListQuery query) {
        return providerService.list(query);
    }

    @PostMapping("/{id}/test-connection")
    public Result<ConnectionTestResult> testConnection(@PathVariable Long id) {
        LlmProviderPo provider = providerService.getById(id);

        if (!provider.getEnabled()) {
            throw new BizException(ErrorCode.PROVIDER_CONFIG_ERROR, "已禁用的供应商无法测试连通性");
        }

        ConnectionTestResult result = connectionTestService.test(provider);
        return Result.ok(result);
    }
}
