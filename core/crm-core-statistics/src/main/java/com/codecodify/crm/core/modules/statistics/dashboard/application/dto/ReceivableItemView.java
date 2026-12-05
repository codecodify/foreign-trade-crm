package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.math.BigDecimal;

/**
 * 同一币种的应收：期末未结订单金额减去期末累计已回款金额。
 */
public record ReceivableItemView(
        String currency,
        BigDecimal outstandingOrderAmount,
        BigDecimal receivedAmount,
        BigDecimal receivableAmount) {
}
