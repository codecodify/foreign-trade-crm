package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.ReceivableItemView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.ReceivableView;

import java.math.BigDecimal;
import java.util.List;

/**
 * 应收卡片：按币种列出期末未结订单金额、期末累计已回款金额与应收金额。
 *
 * @param mainCurrencyTotalAmount 各币种应收金额折算到主币种后的合计
 */
public record ReceivableResponse(List<Item> items, BigDecimal mainCurrencyTotalAmount) {

    public ReceivableResponse {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public static ReceivableResponse from(ReceivableView view) {
        return new ReceivableResponse(
                view.items().stream().map(Item::from).toList(),
                view.mainCurrencyTotalAmount());
    }

    /**
     * 同一币种的应收。
     *
     * @param mainCurrencyReceivableAmount 应收金额折算到主币种：未结订单与已回款分别按各自单据锁定的汇率折算后再相减
     */
    public record Item(
            String currency,
            BigDecimal outstandingOrderAmount,
            BigDecimal receivedAmount,
            BigDecimal receivableAmount,
            BigDecimal mainCurrencyReceivableAmount) {

        public static Item from(ReceivableItemView view) {
            return new Item(
                    view.currency(),
                    view.outstandingOrderAmount(),
                    view.receivedAmount(),
                    view.receivableAmount(),
                    view.mainCurrencyReceivableAmount());
        }
    }
}
