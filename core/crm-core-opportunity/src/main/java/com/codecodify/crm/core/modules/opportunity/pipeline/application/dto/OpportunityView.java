package com.codecodify.crm.core.modules.opportunity.pipeline.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 外贸商机只读视图。
 */
public record OpportunityView(
        long id,
        String name,
        long customerId,
        String customerName,
        Long contactId,
        String contactName,
        String stage,
        int winRate,
        String currency,
        BigDecimal expectedAmount,
        BigDecimal weightedAmount,
        LocalDate expectedCloseDate,
        String loseReason,
        Instant closeTime,
        long ownerUserId,
        String ownerUserName,
        Long deptId,
        Instant lastActivityTime,
        String remark,
        List<OpportunityItemView> items,
        Instant createTime) {

    public OpportunityView {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public OpportunityView withEnrichment(
            String resolvedCustomerName,
            String resolvedContactName,
            String resolvedOwnerName,
            List<OpportunityItemView> resolvedItems) {
        return new OpportunityView(
                id,
                name,
                customerId,
                resolvedCustomerName,
                contactId,
                resolvedContactName,
                stage,
                winRate,
                currency,
                expectedAmount,
                weightedAmount,
                expectedCloseDate,
                loseReason,
                closeTime,
                ownerUserId,
                resolvedOwnerName,
                deptId,
                lastActivityTime,
                remark,
                resolvedItems,
                createTime);
    }
}
