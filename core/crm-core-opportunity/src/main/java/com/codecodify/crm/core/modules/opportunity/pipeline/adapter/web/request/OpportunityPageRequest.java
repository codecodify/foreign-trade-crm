package com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.request;

import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityPageQuery;
import com.codecodify.crm.core.modules.opportunity.support.web.binding.OpportunityHttpIds;

/**
 * 外贸商机分页查询 HTTP 请求参数。
 */
public record OpportunityPageRequest(
        Integer pageNo,
        Integer pageSize,
        String customerId,
        String stage,
        String ownerUserId,
        String keyword) {

    public OpportunityPageQuery toQuery() {
        return new OpportunityPageQuery(
                pageNo == null ? OpportunityPageQuery.DEFAULT_PAGE_NO : pageNo,
                pageSize == null ? OpportunityPageQuery.DEFAULT_PAGE_SIZE : pageSize,
                OpportunityHttpIds.parseOptionalPositive(customerId, "customerId"),
                stage,
                OpportunityHttpIds.parseOptionalPositive(ownerUserId, "ownerUserId"),
                keyword);
    }
}
