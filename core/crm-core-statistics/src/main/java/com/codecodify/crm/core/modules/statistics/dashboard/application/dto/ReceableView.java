package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.util.List;

/**
 * 应收卡片：按币种列出期末未结订单金额、期末累计已回款金额与应收金额。
 */
public record ReceableView(List<ReceivableItemView> items) {

    public ReceableView {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
