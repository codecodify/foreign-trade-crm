package com.codecodify.crm.core.modules.receipt.support.web.response;

/**
 * 统一的字符串化雪花 ID 响应体（防止前端 JavaScript Number 精度丢失）。
 */
public record IdResponse(String id) {

    public static IdResponse of(long id) {
        return new IdResponse(Long.toString(id));
    }
}
