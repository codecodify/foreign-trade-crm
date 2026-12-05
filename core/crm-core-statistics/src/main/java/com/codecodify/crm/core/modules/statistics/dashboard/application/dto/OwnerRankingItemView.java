package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.math.BigDecimal;

/**
 * 人员排行的一行。
 *
 * @param amount 排序依据的数值：订单与回款为折算到主币种的金额，新增客户为客户数
 */
public record OwnerRankingItemView(long ownerUserId, String ownerUserName, long count, BigDecimal amount) {
}
