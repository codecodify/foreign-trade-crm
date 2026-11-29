package com.codecodify.crm.core.modules.order.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 跨模块外贸销售订单与合同只读视图 DTO。
 */
public record OrderDto(
        long id,
        String orderNo,
        String title,
        long customerId,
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
        Instant approveTime,
        Instant confirmTime,
        Instant completeTime,
        long ownerUserId,
        Long deptId,
        long performanceOwnerUserId,
        Long performanceDeptId,
        String remark,
        List<OrderItemDto> items,
        Instant createTime) {

    public OrderDto {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
