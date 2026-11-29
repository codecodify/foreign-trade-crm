package com.codecodify.crm.core.modules.opportunity.support.web.response;

/**
 * 新建记录成功后的雪花 ID 字符串响应（防止前端 JavaScript Number 精度丢失）。
 */
public record IdResponse(String id) {

    public static IdResponse of(long id) {
        return new IdResponse(Long.toString(id));
    }
}
