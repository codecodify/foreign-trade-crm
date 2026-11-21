package com.codecodify.crm.core.modules.customer.support.web.response;

/**
 * 新增接口通用的主键响应，ID 以十进制字符串输出，避免前端 JSON 精度丢失。
 */
public record IdResponse(String id) {

    public static IdResponse of(long id) {
        return new IdResponse(Long.toString(id));
    }
}
