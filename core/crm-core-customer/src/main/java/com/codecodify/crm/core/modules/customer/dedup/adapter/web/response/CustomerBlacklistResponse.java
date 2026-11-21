package com.codecodify.crm.core.modules.customer.dedup.adapter.web.response;

import com.codecodify.crm.core.modules.customer.dedup.application.dto.BlacklistView;

import java.time.Instant;

/**
 * 建档黑名单条目响应 DTO。
 */
public record CustomerBlacklistResponse(
        String id,
        int matchType,
        String matchValue,
        String normalizedValue,
        String reason,
        int status,
        Instant createTime) {

    public static CustomerBlacklistResponse from(BlacklistView view) {
        return new CustomerBlacklistResponse(
                Long.toString(view.id()),
                view.matchType(),
                view.matchValue(),
                view.normalizedValue(),
                view.reason(),
                view.status(),
                view.createTime());
    }
}
