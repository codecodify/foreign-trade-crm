package com.codecodify.crm.core.modules.activity.support.web.response;

/**
 * 写操作统一返回的布尔成功响应。
 */
public record MutationResponse(boolean success) {

    public static final MutationResponse OK = new MutationResponse(true);

    public static MutationResponse of(boolean success) {
        return success ? OK : new MutationResponse(false);
    }
}
