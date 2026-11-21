package com.codecodify.crm.core.modules.customer.support.web.response;

/**
 * 写操作接口通用的布尔结果响应。
 */
public record MutationResponse(boolean success) {

    public static final MutationResponse OK = new MutationResponse(true);

    public static MutationResponse of(boolean success) {
        return success ? OK : new MutationResponse(false);
    }
}
