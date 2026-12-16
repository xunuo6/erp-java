package com.xunuo.erp.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** 订单号生成：前缀 + YYYYMMDD + HHMMSS + 毫秒3位（对应 Python generate_order_no） */
public final class OrderNoUtil {
    private OrderNoUtil() {}

    public static String generate(String prefix) {
        LocalDateTime now = LocalDateTime.now();
        return prefix
                + now.format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                + now.format(DateTimeFormatter.ofPattern("HHmmssSSS"));
    }
}
