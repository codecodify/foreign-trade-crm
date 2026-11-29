package com.codecodify.crm.core.modules.quotation.quote.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 新建外贸报价单命令。
 */
public record QuotationCreateCommand(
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
        Long ownerUserId,
        String remark,
        List<QuotationItemCommand> items) {

    public QuotationCreateCommand {
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if (opportunityId != null && opportunityId <= 0L) {
            throw new InvalidParameterException("opportunityId 必须大于 0");
        }
        if (contactId != null && contactId <= 0L) {
            throw new InvalidParameterException("contactId 必须大于 0");
        }
        if (ownerUserId != null && ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        items = items == null ? List.of() : List.copyOf(items);
    }
}
