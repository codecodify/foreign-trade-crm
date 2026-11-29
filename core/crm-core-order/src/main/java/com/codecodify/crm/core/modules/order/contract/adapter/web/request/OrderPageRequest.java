package com.codecodify.crm.core.modules.order.contract.adapter.web.request;

import com.codecodify.crm.core.modules.order.contract.application.dto.OrderPageQuery;
import com.codecodify.crm.core.modules.order.support.web.binding.OrderHttpIds;

/**
 * 销售订单分页查询 HTTP 请求参数。
 */
public record OrderPageRequest(
        Integer pageNo,
        Integer pageSize,
        String customerId,
        String opportunityId,
        String quotationId,
        Integer approvalStatus,
        Integer fulfillmentStatus,
        String ownerUserId,
        String keyword) {

    public OrderPageQuery toQuery() {
        return new OrderPageQuery(
                pageNo == null ? 1 : pageNo,
                pageSize == null ? 20 : pageSize,
                OrderHttpIds.parseOptionalPositive(customerId, "customerId"),
                OrderHttpIds.parseOptionalPositive(opportunityId, "opportunityId"),
                OrderHttpIds.parseOptionalPositive(quotationId, "quotationId"),
                approvalStatus,
                fulfillmentStatus,
                OrderHttpIds.parseOptionalPositive(ownerUserId, "ownerUserId"),
                keyword);
    }
}
