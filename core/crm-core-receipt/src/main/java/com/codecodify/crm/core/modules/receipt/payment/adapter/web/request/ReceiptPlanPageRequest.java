package com.codecodify.crm.core.modules.receipt.payment.adapter.web.request;

import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanPageQuery;
import com.codecodify.crm.core.modules.receipt.support.web.binding.ReceiptHttpIds;

/**
 * 回款计划分页查询 HTTP 请求参数。
 */
public record ReceiptPlanPageRequest(
        Integer pageNo,
        Integer pageSize,
        String customerId,
        String orderId,
        Integer status,
        String ownerUserId) {

    public ReceiptPlanPageQuery toQuery() {
        return new ReceiptPlanPageQuery(
                pageNo == null ? 1 : pageNo,
                pageSize == null ? 20 : pageSize,
                ReceiptHttpIds.parseOptionalPositive(customerId, "customerId"),
                ReceiptHttpIds.parseOptionalPositive(orderId, "orderId"),
                status,
                ReceiptHttpIds.parseOptionalPositive(ownerUserId, "ownerUserId"));
    }
}
