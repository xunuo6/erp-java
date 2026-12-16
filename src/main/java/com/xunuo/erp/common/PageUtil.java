package com.xunuo.erp.common;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 分页结果封装：完全复刻 Python 版 paginate_query 的返回结构
 * {data, total, page, per_page, total_pages}
 */
public final class PageUtil {

    private PageUtil() {}

    public static Map<String, Object> page(List<?> data, long total, int page, int perPage) {
        if (page < 1) page = 1;
        if (perPage < 1) perPage = 20;
        long totalPages = total > 0 ? Math.max((total + perPage - 1) / perPage, 1) : 1;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("data", data);
        result.put("total", total);
        result.put("page", page);
        result.put("per_page", perPage);
        result.put("total_pages", totalPages);
        return result;
    }

    public static Map<String, Object> ok(String message) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("message", message);
        return result;
    }
}
