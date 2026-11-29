package com.codecodify.crm.core.modules.opportunity.pipeline.application.dto;

import java.util.List;

/**
 * 外贸商机分页查询结果视图。
 */
public record OpportunityPageView(long total, List<OpportunityView> items) {

    public OpportunityPageView {
        items = List.copyOf(items);
    }
}
