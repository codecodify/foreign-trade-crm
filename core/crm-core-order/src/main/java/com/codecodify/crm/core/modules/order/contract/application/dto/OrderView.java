package com.codecodify.crm.core.modules.order.contract.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 外贸销售订单与合同只读视图。
 */
public record OrderView(
        long id,
        String orderNo,
        String title,
        long customerId,
        String customerName,
        Long opportunityId,
        Long quotationId,
        Long contactId,
        String currency,
        BigDecimal exchangeRate,
        String incoterm,
        String paymentTerms,
        LocalDate orderDate,
        LocalDate deliveryDate,
        BigDecimal discountPercent,
        BigDecimal freightAmount,
        BigDecimal insuranceAmount,
        BigDecimal itemsTotalAmount,
        BigDecimal totalAmount,
        int approvalStatus,
        int fulfillmentStatus,
        boolean locked,
        String rejectReason,
        String cancelReason,
        Long approverUserId,
        Instant approveTime,
        Instant confirmTime,
        Instant completeTime,
        Instant cancelTime,
        long ownerUserId,
        String ownerUserName,
        Long deptId,
        long performanceOwnerUserId,
        String performanceOwnerUserName,
        Long performanceDeptId,
        String remark,
        List<OrderItemView> items,
        Instant createTime) {

    public OrderView {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public OrderView withEnrichment(
            String customerDisplayName,
            String ownerDisplayName,
            String perfOwnerDisplayName,
            List<OrderItemView> itemViews) {
        return new OrderView(
                id,
                orderNo,
                title,
                customerId,
                customerDisplayName,
                opportunityId,
                quotationId,
                contactId,
                currency,
                exchangeRate,
                incoterm,
                paymentTerms,
                orderDate,
                deliveryDate,
                discountPercent,
                freightAmount,
                insuranceAmount,
                itemsTotalAmount,
                totalAmount,
                approvalStatus,
                fulfillmentStatus,
                locked,
                rejectReason,
                cancelReason,
                approverUserId,
                approveTime,
                confirmTime,
                completeTime,
                cancelTime,
                ownerUserId,
                ownerDisplayName,
                deptId,
                performanceOwnerUserId,
                perfOwnerDisplayName,
                performanceDeptId,
                remark,
                itemViews,
                createTime);
    }
}
