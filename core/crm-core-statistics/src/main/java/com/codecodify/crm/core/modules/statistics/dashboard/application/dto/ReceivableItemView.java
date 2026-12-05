package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.math.BigDecimal;

/**
 * 同一币种的应收：期末未结订单金额减去期末累计已回款金额。
 *
 * @param mainCurrencyReceivableAmount 应收金额折算到主币种：未结订单与已回款分别按各自单据锁定的汇率折算后再相减
 */
public record ReceivableItemView(
        String currency,
        BigDecimal outstandingOrderAmount,
        BigDecimal receivedAmount,
        BigDecimal receivableAmount,
        BigDecimal mainCurrencyReceivableAmount) {
}
