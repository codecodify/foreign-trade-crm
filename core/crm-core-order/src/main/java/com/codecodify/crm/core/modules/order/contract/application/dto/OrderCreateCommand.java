package com.codecodify.crm.core.modules.order.contract.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 新建销售订单命令。
 */
public record OrderCreateCommand(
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
        Long ownerUserId,
        Long performanceOwnerUserId,
        String remark,
        List<OrderItemCommand> items) {

    public OrderCreateCommand {
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if (title == null || title.isBlank()) {
            throw new InvalidParameterException("订单名称 title 不能为空");
        }
        if (opportunityId != null && opportunityId <= 0L) {
            throw new InvalidParameterException("opportunityId 必须大于 0");
        }
        if (quotationId != null && quotationId <= 0L) {
            throw new InvalidParameterException("quotationId 必须大于 0");
        }
        if (contactId != null && contactId <= 0L) {
            throw new InvalidParameterException("contactId 必须大于 0");
        }
        if (ownerUserId != null && ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        if (performanceOwnerUserId != null && performanceOwnerUserId <= 0L) {
            throw new InvalidParameterException("performanceOwnerUserId 必须大于 0");
        }
        items = items == null ? List.of() : List.copyOf(items);
    }
}
