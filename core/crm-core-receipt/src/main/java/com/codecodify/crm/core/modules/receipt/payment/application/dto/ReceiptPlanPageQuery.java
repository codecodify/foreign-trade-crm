package com.codecodify.crm.core.modules.receipt.payment.application.dto;

import com.codecodify.crm.core.common.pagination.PageSize;

/**
 * 回款计划分页查询条件。
 */
public record ReceiptPlanPageQuery(
        int pageNo,
        int pageSize,
        Long customerId,
        Long orderId,
        Integer status,
        Long ownerUserId) {

    public ReceiptPlanPageQuery {
        pageNo = Math.max(1, pageNo);
        pageSize = PageSize.normalize(pageSize);
    }

    public static ReceiptPlanPageQuery defaultQuery() {
        return new ReceiptPlanPageQuery(1, 20, null, null, null, null);
    }
}
