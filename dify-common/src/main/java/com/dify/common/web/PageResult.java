package com.dify.common.web;

import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PageResult<T> extends Result<List<T>> {

    private long total;
    private int page;
    private int size;

    public PageResult() {
    }

    private PageResult(int code, String message, List<T> data, long total, int page, int size) {
        super(code, message, data);
        this.total = total;
        this.page = page;
        this.size = size;
    }

    public static <T> PageResult<T> ok(List<T> data, long total, int page, int size) {
        return new PageResult<>(200, "success", data, total, page, size);
    }
}
