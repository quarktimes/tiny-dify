package com.dify.demo.controller;

import com.dify.common.web.PageHelper;
import com.dify.common.web.PageResult;
import com.dify.common.web.Result;
import com.dify.demo.dto.DemoItemCreateRequest;
import com.dify.demo.dto.DemoItemUpdateRequest;
import com.dify.demo.entity.DemoItem;
import com.dify.demo.service.DemoItemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/demo-items")
@RequiredArgsConstructor
public class DemoItemController {

    private final DemoItemService demoItemService;

    @GetMapping
    public PageResult<DemoItem> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return PageHelper.toPageResult(demoItemService.list(page, pageSize));
    }

    @GetMapping("/{id}")
    public Result<DemoItem> getById(@PathVariable Long id) {
        return Result.ok(demoItemService.getById(id));
    }

    @PostMapping
    public Result<DemoItem> create(@Valid @RequestBody DemoItemCreateRequest req) {
        return Result.ok(demoItemService.create(req));
    }

    @PutMapping("/{id}")
    public Result<DemoItem> update(@PathVariable Long id, @Valid @RequestBody DemoItemUpdateRequest req) {
        return Result.ok(demoItemService.update(id, req));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        demoItemService.delete(id);
        return Result.ok();
    }
}
