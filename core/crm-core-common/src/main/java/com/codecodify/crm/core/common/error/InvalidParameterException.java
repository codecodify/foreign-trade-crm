package com.codecodify.crm.core.common.error;

/**
 * 面向调用方的请求参数校验异常，错误提示可以直接返回给前端。
 * 继承自 {@link IllegalArgumentException}，方便兼容原有的参数校验断言。
 */
public class InvalidParameterException extends IllegalArgumentException {

    public InvalidParameterException(String message) {
        super(message);
    }

    public InvalidParameterException(String message, Throwable cause) {
        super(message, cause);
    }
}
