package com.codecodify.crm.core.modules.customer.pool.adapter.web.response;

import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolConfigView;
import com.codecodify.crm.core.modules.customer.support.web.binding.CustomerHttpIds;

import java.time.Instant;

/**
 * 公海与私海额度规则配置响应 DTO。
 */
public record CustomerPoolConfigResponse(
        String id,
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

    public static CustomerPoolConfigResponse from(PoolConfigView view) {
        return new CustomerPoolConfigResponse(
                CustomerHttpIds.format(view.id()),
                view.enabled(),
                view.defaultFollowExpireDays(),
                view.defaultDealExpireDays(),
                view.levelFollowDaysJson(),
                view.notifyDays(),
                view.cooldownDays(),
                view.maxOwnerCount(),
                view.dealCountInLimit(),
                view.maxLockCount(),
                view.maxClaimPerMonth(),
                view.updateTime());
    }
}
