package com.codecodify.crm.core.common.error;

/**
 * 统一的错误响应体。
 */
public record ErrorBody(int code, String message) {
}
