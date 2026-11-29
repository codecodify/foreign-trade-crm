package com.codecodify.crm.core.modules.order.contract.application.dto;

import com.codecodify.crm.core.common.pagination.PageSize;

/**
 * 销售订单分页查询参数。
 */
public record OrderPageQuery(
        int pageNo,
        int pageSize,
        Long customerId,
        Long opportunityId,
        Long quotationId,
        Integer approvalStatus,
        Integer fulfillmentStatus,
        Long ownerUserId,
        String keyword) {

    public OrderPageQuery {
        pageNo = Math.max(1, pageNo);
        pageSize = PageSize.normalize(pageSize);
    }

    public static OrderPageQuery defaultQuery() {
        return new OrderPageQuery(1, 20, null, null, null, null, null, null, null);
    }
}
