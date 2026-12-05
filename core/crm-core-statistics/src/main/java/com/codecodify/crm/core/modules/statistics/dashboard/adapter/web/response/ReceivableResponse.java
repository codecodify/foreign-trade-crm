package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.ReceivableItemView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.ReceableView;

import java.math.BigDecimal;
import java.util.List;

/**
 * 应收卡片：按币种列出期末未结订单金额、期末累计已回款金额与应收金额。
 */
public record ReceivableResponse(List<Item> items) {

    public ReceivableResponse {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public static ReceivableResponse from(ReceableView view) {
        return new ReceivableResponse(view.items().stream().map(Item::from).toList());
    }

    /** 同一币种的应收。 */
    public record Item(
            String currency,
            BigDecimal outstandingOrderAmount,
            BigDecimal receivedAmount,
            BigDecimal receivableAmount) {

        public static Item from(ReceivableItemView view) {
            return new Item(
                    view.currency(), view.outstandingOrderAmount(), view.receivedAmount(), view.receivableAmount());
        }
    }
}
