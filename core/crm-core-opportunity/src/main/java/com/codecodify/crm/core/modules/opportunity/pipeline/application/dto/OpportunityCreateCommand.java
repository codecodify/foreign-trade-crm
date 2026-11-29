package com.codecodify.crm.core.modules.opportunity.pipeline.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 新建外贸商机命令（可同时附带意向产品明细）。
 */
public record OpportunityCreateCommand(
        String name,
        long customerId,
        Long contactId,
        String stage,
        Integer winRate,
        String currency,
        BigDecimal expectedAmount,
        LocalDate expectedCloseDate,
        Long ownerUserId,
        String remark,
        List<OpportunityItemCommand> items) {

    public OpportunityCreateCommand {
        if (name == null || name.isBlank()) {
            throw new InvalidParameterException("name 不能为空");
        }
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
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
