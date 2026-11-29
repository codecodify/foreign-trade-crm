package com.codecodify.crm.core.modules.quotation.quote.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 修改草稿或已驳回报价单命令（整单重算价格与底价/折扣审批红线）。
 */
public record QuotationUpdateCommand(
        long id,
        Long opportunityId,
        Long contactId,
        String currency,
        BigDecimal exchangeRate,
        String incoterm,
        LocalDate validUntil,
        BigDecimal discountPercent,
        BigDecimal freightAmount,
        BigDecimal insuranceAmount,
        String remark,
        List<QuotationItemCommand> items) {

    public QuotationUpdateCommand {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        if (opportunityId != null && opportunityId <= 0L) {
            throw new InvalidParameterException("opportunityId 必须大于 0");
        }
        if (contactId != null && contactId <= 0L) {
            throw new InvalidParameterException("contactId 必须大于 0");
        }
        items = items == null ? List.of() : List.copyOf(items);
    }
}
