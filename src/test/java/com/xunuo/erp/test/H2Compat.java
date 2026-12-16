package com.xunuo.erp.test;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** H2 测试环境：提供 MySQL DATE_FORMAT 兼容函数 */
public final class H2Compat {
    private H2Compat() {}

    public static String dateFormat(Timestamp ts, String pattern) {
        if (ts == null) return null;
        LocalDateTime dt = ts.toLocalDateTime();
        // MySQL %Y-%m-%d / %Y-%m -> Java 格式
        String javaPattern = pattern.replace("%Y", "yyyy").replace("%m", "MM").replace("%d", "dd");
        return dt.format(DateTimeFormatter.ofPattern(javaPattern));
    }
}
