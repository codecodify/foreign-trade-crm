package com.codecodify.crm.core.modules.customer.dedup.application.dto;

import java.util.List;

/**
 * 建档黑名单分页结果视图。
 */
public record BlacklistPageView(long total, List<BlacklistView> items) {

    public BlacklistPageView {
        items = List.copyOf(items);
    }
}
