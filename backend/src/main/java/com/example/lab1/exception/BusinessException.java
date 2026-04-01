package com.example.lab1.exception;

/**
 * 业务规则失败时抛出，由全局异常处理器转换为 {@link com.example.lab1.common.Result}。
 */
public class BusinessException extends RuntimeException {

    private final int code;

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
