package com.codecodify.crm.core.modules.customer.profile.adapter.web.response;

import java.util.List;

/**
 * 客户分页查询响应。
 */
public record CustomerPageResponse(long total, List<CustomerResponse> list) {

    public CustomerPageResponse {
        list = List.copyOf(list);
    }
}
