package com.codecodify.crm.core.modules.receipt.payment.adapter.web.request;

import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPageQuery;
import com.codecodify.crm.core.modules.receipt.support.web.binding.ReceiptHttpIds;

/**
 * 回款单分页查询 HTTP 请求参数。
 */
public record ReceiptPageRequest(
        Integer pageNo,
        Integer pageSize,
        String customerId,
        String orderId,
        String planId,
        Integer status,
        String ownerUserId,
        String keyword) {

    public ReceiptPageQuery toQuery() {
        return new ReceiptPageQuery(
                pageNo == null ? 1 : pageNo,
                pageSize == null ? 20 : pageSize,
                ReceiptHttpIds.parseOptionalPositive(customerId, "customerId"),
                ReceiptHttpIds.parseOptionalPositive(orderId, "orderId"),
                ReceiptHttpIds.parseOptionalPositive(planId, "planId"),
                status,
                ReceiptHttpIds.parseOptionalPositive(ownerUserId, "ownerUserId"),
                keyword);
    }
}
