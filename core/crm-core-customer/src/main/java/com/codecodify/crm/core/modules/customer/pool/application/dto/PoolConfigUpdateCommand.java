package com.codecodify.crm.core.modules.customer.pool.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 更新公海与私海额度规则配置命令。
 */
public record PoolConfigUpdateCommand(
        boolean enabled,
        int defaultFollowExpireDays,
        int defaultDealExpireDays,
        String levelFollowDaysJson,
        int notifyDays,
        int cooldownDays,
        int maxOwnerCount,
        boolean dealCountInLimit,
        int maxLockCount,
        int maxClaimPerMonth) {

    public PoolConfigUpdateCommand {
        if (defaultFollowExpireDays < 1 || defaultFollowExpireDays > 3_650) {
            throw new InvalidParameterException("defaultFollowExpireDays 必须在 1..3650 之间");
        }
        if (defaultDealExpireDays < 1 || defaultDealExpireDays > 3_650) {
            throw new InvalidParameterException("defaultDealExpireDays 必须在 1..3650 之间");
        }
        if (levelFollowDaysJson == null || levelFollowDaysJson.isBlank()) {
            throw new InvalidParameterException("levelFollowDaysJson 不能为空");
        }
        if (notifyDays < 1 || notifyDays > 90) {
            throw new InvalidParameterException("notifyDays 必须在 1..90 之间");
        }
        if (cooldownDays < 0 || cooldownDays > 365) {
            throw new InvalidParameterException("cooldownDays 必须在 0..365 之间");
        }
        if (maxOwnerCount < 1 || maxOwnerCount > 100_000) {
            throw new InvalidParameterException("maxOwnerCount 必须在 1..100000 之间");
        }
        if (maxLockCount < 0 || maxLockCount > 10_000) {
            throw new InvalidParameterException("maxLockCount 必须在 0..10000 之间");
        }
        if (maxClaimPerMonth < 1 || maxClaimPerMonth > 100_000) {
            throw new InvalidParameterException("maxClaimPerMonth 必须在 1..100000 之间");
        }
        levelFollowDaysJson = levelFollowDaysJson.trim();
    }
}
