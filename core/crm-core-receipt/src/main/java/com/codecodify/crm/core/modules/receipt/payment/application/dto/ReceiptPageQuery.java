package com.codecodify.crm.core.modules.receipt.payment.application.dto;

import com.codecodify.crm.core.common.pagination.PageSize;

/**
 * 回款单分页查询条件。
 */
public record ReceiptPageQuery(
        int pageNo,
        int pageSize,
        Long customerId,
        Long orderId,
        Long planId,
        Integer status,
        Long ownerUserId,
        String keyword) {

    public ReceiptPageQuery {
        pageNo = Math.max(1, pageNo);
        pageSize = PageSize.normalize(pageSize);
    }

    public static ReceiptPageQuery defaultQuery() {
        return new ReceiptPageQuery(1, 20, null, null, null, null, null, null);
    }
}
