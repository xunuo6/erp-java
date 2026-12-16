package com.xunuo.erp.common;

import lombok.Getter;

/**
 * 业务异常：对应 Python 版 jsonify({'error': ...}), 状态码
 */
@Getter
public class ApiException extends RuntimeException {

    private final int code;

    public ApiException(int code, String message) {
        super(message);
        this.code = code;
    }

    public static ApiException badRequest(String message) {
        return new ApiException(400, message);
    }

    public static ApiException notFound(String message) {
        return new ApiException(404, message);
    }

    public static ApiException serverError(String message) {
        return new ApiException(500, message);
    }
}
