package com.dify.demo.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dify.demo.dto.DemoItemCreateRequest;
import com.dify.demo.dto.DemoItemUpdateRequest;
import com.dify.demo.entity.DemoItem;

public interface DemoItemService {

    DemoItem getById(Long id);

    IPage<DemoItem> list(int page, int pageSize);

    DemoItem create(DemoItemCreateRequest req);

    DemoItem update(Long id, DemoItemUpdateRequest req);

    void delete(Long id);
}
