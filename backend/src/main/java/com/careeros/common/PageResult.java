package com.careeros.common;

import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;

public record PageResult<T>(List<T> items, int page, int size, long totalElements, long totalPages) {
    public static int offset(int page, int size) {
        if (page < 0 || size < 1 || size > 100 || page > Integer.MAX_VALUE / size)
            throw Workspace.invalid("Use a zero-based page and a size between 1 and 100.");
        return page * size;
    }

    public static <T> PageResult<T> of(List<T> items, int page, int size, long count) {
        return new PageResult<>(items, page, size, count, Math.ceilDiv(count, size));
    }

    // Callers supply fixed SQL fragments and bind values. Ordering always has a unique tie breaker.
    public static <T> PageResult<T> query(JdbcClient db, Class<T> type, int page, int size,
            String columns, String from, String order, Object... args) {
        int start = offset(page, size);
        long count = db.sql("select count(*) " + from).params(args).query(Long.class).single();
        var items = db.sql("select " + columns + " " + from + " order by " + order + " limit ? offset ?")
            .params(args).param(size).param(start).query(type).list();
        return of(items, page, size, count);
    }
}
