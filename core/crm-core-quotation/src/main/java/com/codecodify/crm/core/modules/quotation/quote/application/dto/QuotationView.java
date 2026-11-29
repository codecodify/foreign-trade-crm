package com.codecodify.crm.core.modules.quotation.quote.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 外贸报价单与形式发票（PI）只读视图。
 */
public record QuotationView(
        long id,
        String quoteNo,
        long customerId,
        String customerName,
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
        Long approverUserId,
        Instant approveTime,
        Instant sentTime,
        Instant confirmTime,
        String piNo,
        Instant piTime,
        long ownerUserId,
        String ownerUserName,
        Long deptId,
        String remark,
        List<QuotationItemView> items,
        Instant createTime) {

    public QuotationView {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public QuotationView withEnrichment(
            String resolvedCustomerName,
            String resolvedOwnerName,
            List<QuotationItemView> resolvedItems) {
        return new QuotationView(
                id,
                quoteNo,
                customerId,
                resolvedCustomerName,
                opportunityId,
                contactId,
                currency,
                exchangeRate,
                incoterm,
                validUntil,
                discountPercent,
                freightAmount,
                insuranceAmount,
                itemsTotalAmount,
                totalAmount,
                approvalRequired,
                status,
                rejectReason,
                approverUserId,
                approveTime,
                sentTime,
                confirmTime,
                piNo,
                piTime,
                ownerUserId,
                resolvedOwnerName,
                deptId,
                remark,
                resolvedItems,
                createTime);
    }
}
