package com.codecodify.crm.core.modules.receipt.payment.application.dto;

import java.util.List;

/**
 * 回款计划分页只读视图。
 */
public record ReceiptPlanPageView(long total, List<ReceiptPlanView> items) {

    public ReceiptPlanPageView {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
