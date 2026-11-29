package com.codecodify.crm.core.modules.order.contract.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 修改草稿或已驳回状态销售订单命令。
 */
public record OrderUpdateCommand(
        long id,
        String title,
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
        String remark,
        List<OrderItemCommand> items) {

    public OrderUpdateCommand {
        if (id <= 0L) {
            throw new InvalidParameterException("订单 id 必须大于 0");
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
        items = items == null ? List.of() : List.copyOf(items);
    }
}
