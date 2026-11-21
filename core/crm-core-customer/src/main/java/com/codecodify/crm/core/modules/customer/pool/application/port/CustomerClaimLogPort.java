package com.codecodify.crm.core.modules.customer.pool.application.port;

import java.time.Instant;

/**
 * 公海月度领取计数日志写入与统计端口。
 */
public interface CustomerClaimLogPort {

    /** 记录一条公海客户主动领取日志。 */
    void appendClaimLog(long customerId, long userId, int claimYearMonth, Instant claimTime);

    /** 统计指定用户在给定自然月（如 202611）内的公海主动领取次数。 */
    long countMonthlyClaims(long userId, int claimYearMonth);
}
