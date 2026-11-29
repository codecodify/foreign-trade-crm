package com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.response;

import java.util.List;

/**
 * 外贸商机分页查询响应。
 */
public record OpportunityPageResponse(long total, List<OpportunityResponse> list) {

    public OpportunityPageResponse {
        list = List.copyOf(list);
    }
}
