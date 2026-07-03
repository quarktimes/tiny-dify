package com.dify.common.web;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

public class PageHelper {

    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    public static <T> Page<T> toPage(Integer page, Integer pageSize) {
        int p = page != null ? Math.max(1, page) : 1;
        int s = pageSize != null ? Math.max(1, Math.min(MAX_SIZE, pageSize)) : DEFAULT_SIZE;
        return new Page<>(p, s);
    }

    public static <T> PageResult<T> toPageResult(IPage<T> iPage) {
        return PageResult.ok(
                iPage.getRecords(),
                iPage.getTotal(),
                (int) iPage.getCurrent(),
                (int) iPage.getSize()
        );
    }
}
