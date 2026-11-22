package com.codecodify.crm.core.modules.activity.support.web.response;

/**
 * 新建记录统一返回的字符串 ID 响应。
 */
public record IdResponse(String id) {

    public static IdResponse of(long id) {
        return new IdResponse(Long.toString(id));
    }
}
