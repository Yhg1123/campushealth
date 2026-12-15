package com.example.questionnaire.common;

/**
 * 可预期的业务异常，code 与 HTTP 状态码保持一致（400/404/409/500）。
 */
public class BusinessException extends RuntimeException {

    private final int code;

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BusinessException(String message) {
        this(400, message);
    }

    public int getCode() {
        return code;
    }
}
