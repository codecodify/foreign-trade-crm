package com.codecodify.crm.core.modules.opportunity.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 跨模块外贸商机只读视图 DTO。
 */
public record OpportunityDto(
        long id,
        String name,
        long customerId,
        Long contactId,
        String stage,
        int winRate,
        String currency,
        BigDecimal expectedAmount,
        BigDecimal weightedAmount,
        LocalDate expectedCloseDate,
        String loseReason,
        Instant closeTime,
        long ownerUserId,
        Long deptId,
        Instant lastActivityTime,
        String remark,
        List<OpportunityItemDto> items,
        Instant createTime) {

    public OpportunityDto {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
