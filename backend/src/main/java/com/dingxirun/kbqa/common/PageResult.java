package com.dingxirun.kbqa.common;

import com.baomidou.mybatisplus.core.metadata.IPage;

import java.util.List;

public record PageResult<T>(long page, long size, long total, long pages, List<T> records) {

    public static <T> PageResult<T> from(IPage<T> source) {
        return new PageResult<>(
                source.getCurrent(),
                source.getSize(),
                source.getTotal(),
                source.getPages(),
                source.getRecords()
        );
    }
}
