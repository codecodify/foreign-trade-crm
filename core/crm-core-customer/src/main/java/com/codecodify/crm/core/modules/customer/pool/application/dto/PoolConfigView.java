package com.codecodify.crm.core.modules.customer.pool.application.dto;

import java.time.Instant;

/**
 * 公海与私海额度规则配置只读视图。
 */
public record PoolConfigView(
        long id,
        boolean enabled,
        int defaultFollowExpireDays,
        int defaultDealExpireDays,
        String levelFollowDaysJson,
        int notifyDays,
        int cooldownDays,
        int maxOwnerCount,
        boolean dealCountInLimit,
        int maxLockCount,
        int maxClaimPerMonth,
        Instant updateTime) {
}
