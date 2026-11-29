package com.codecodify.crm.core.modules.lead.support.web.response;

/**
 * 写操作（更新/删除/状态变更）统一布尔响应。
 */
public record MutationResponse(boolean success) {

    public static final MutationResponse OK = new MutationResponse(true);

    public static MutationResponse of(boolean success) {
        return success ? OK : new MutationResponse(false);
    }
}
