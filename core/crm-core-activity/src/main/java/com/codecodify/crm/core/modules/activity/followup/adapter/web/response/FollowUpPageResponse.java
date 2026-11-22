package com.codecodify.crm.core.modules.activity.followup.adapter.web.response;

import java.util.List;

/**
 * 跟进记录分页查询响应。
 */
public record FollowUpPageResponse(long total, List<FollowUpResponse> list) {

    public FollowUpPageResponse {
        list = List.copyOf(list);
    }
}
