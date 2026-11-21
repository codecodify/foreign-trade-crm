package com.codecodify.crm.core.modules.customer.profile.application.dto;

import java.util.List;

/**
 * 客户分页查询结果视图。
 */
public record CustomerPageView(long total, List<CustomerView> items) {

    public CustomerPageView {
        items = List.copyOf(items);
    }
}
