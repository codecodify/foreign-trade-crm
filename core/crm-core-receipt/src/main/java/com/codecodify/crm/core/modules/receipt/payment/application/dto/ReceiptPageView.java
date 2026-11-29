package com.codecodify.crm.core.modules.receipt.payment.application.dto;

import java.util.List;

/**
 * 回款单分页只读视图。
 */
public record ReceiptPageView(long total, List<ReceiptView> items) {

    public ReceiptPageView {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
