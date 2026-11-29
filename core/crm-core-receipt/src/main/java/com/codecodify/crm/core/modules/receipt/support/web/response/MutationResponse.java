package com.codecodify.crm.core.modules.receipt.support.web.response;

/**
 * 统一的写操作布尔结果响应体。
 */
public record MutationResponse(boolean success) {

    public static final MutationResponse OK = new MutationResponse(true);

    public static MutationResponse of(boolean success) {
        return new MutationResponse(success);
    }
}
