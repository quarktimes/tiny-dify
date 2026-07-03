package com.dify.demo.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dify.common.exception.BizException;
import com.dify.common.exception.ErrorCode;
import com.dify.demo.dto.DemoItemCreateRequest;
import com.dify.demo.dto.DemoItemUpdateRequest;
import com.dify.demo.entity.DemoItem;
import com.dify.demo.mapper.DemoItemMapper;
import com.dify.demo.service.DemoItemService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DemoItemServiceImpl implements DemoItemService {

    private final DemoItemMapper mapper;

    @Override
    public DemoItem getById(Long id) {
        DemoItem item = mapper.selectById(id);
        if (item == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return item;
    }

    @Override
    public IPage<DemoItem> list(int page, int pageSize) {
        return mapper.selectPage(new Page<>(page, pageSize), null);
    }

    @Override
    public DemoItem create(DemoItemCreateRequest req) {
        DemoItem item = new DemoItem();
        item.setName(req.getName());
        item.setStatus(req.getStatus());
        mapper.insert(item);
        return item;
    }

    @Override
    public DemoItem update(Long id, DemoItemUpdateRequest req) {
        DemoItem item = getById(id);
        item.setName(req.getName());
        item.setStatus(req.getStatus());
        mapper.updateById(item);
        return item;
    }

    @Override
    public void delete(Long id) {
        DemoItem item = getById(id);
        mapper.deleteById(item.getId());
    }
}
