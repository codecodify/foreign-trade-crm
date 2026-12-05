package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 应收卡片：按币种列出期末未结订单金额、期末累计已回款金额与应收金额。
 *
 * @param mainCurrencyTotalAmount 各币种应收金额折算到主币种后的合计
 */
public record ReceivableView(List<ReceivableItemView> items, BigDecimal mainCurrencyTotalAmount) {

    public ReceivableView {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
