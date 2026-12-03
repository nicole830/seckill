package com.example.seckill.exception;

/**
 * 业务异常，携带可直接展示给用户的提示信息。
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
