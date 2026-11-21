package com.codecodify.crm.core.modules.customer.dedup.adapter.web.response;

import java.util.List;

/**
 * 建档黑名单分页查询响应。
 */
public record CustomerBlacklistPageResponse(long total, List<CustomerBlacklistResponse> list) {

    public CustomerBlacklistPageResponse {
        list = List.copyOf(list);
    }
}
