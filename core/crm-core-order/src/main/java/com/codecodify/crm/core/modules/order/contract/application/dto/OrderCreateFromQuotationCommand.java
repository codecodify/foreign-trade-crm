package com.codecodify.crm.core.modules.order.contract.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.LocalDate;

/**
 * 从已批准报价单或形式发票（PI）一键转销售订单命令。
 */
public record OrderCreateFromQuotationCommand(
        long quotationId,
        String orderNo,
        String title,
        String paymentTerms,
        LocalDate orderDate,
        LocalDate deliveryDate,
        Long performanceOwnerUserId,
        String remark) {

    public OrderCreateFromQuotationCommand {
        if (quotationId <= 0L) {
            throw new InvalidParameterException("quotationId 必须大于 0");
        }
        if (performanceOwnerUserId != null && performanceOwnerUserId <= 0L) {
            throw new InvalidParameterException("performanceOwnerUserId 必须大于 0");
        }
    }
}
