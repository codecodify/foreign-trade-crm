package com.codecodify.crm.core.modules.quotation.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 跨模块外贸报价单与形式发票（PI）只读视图 DTO。
 */
public record QuotationDto(
        long id,
        String quoteNo,
        long customerId,
        Long opportunityId,
        Long contactId,
        String currency,
        BigDecimal exchangeRate,
        String incoterm,
        LocalDate validUntil,
        BigDecimal discountPercent,
        BigDecimal freightAmount,
        BigDecimal insuranceAmount,
        BigDecimal itemsTotalAmount,
        BigDecimal totalAmount,
        boolean approvalRequired,
        int status,
        String rejectReason,
        String piNo,
        Instant piTime,
        long ownerUserId,
        Long deptId,
        String remark,
        List<QuotationItemDto> items,
        Instant createTime) {

    public QuotationDto {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
