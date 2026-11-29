package com.codecodify.crm.core.modules.lead.lead.application.dto;

import java.util.List;

/**
 * 外贸线索分页查询结果视图。
 */
public record LeadPageView(long total, List<LeadView> items) {

    public LeadPageView {
        items = List.copyOf(items);
    }
}
