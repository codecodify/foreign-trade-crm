package com.codecodify.crm.core.modules.customer.dedup.application.dto;

import java.time.Instant;

/**
 * 建档黑名单条目只读视图。
 */
public record BlacklistView(
        long id,
        int matchType,
        String matchValue,
        String normalizedValue,
        String reason,
        int status,
        Instant createTime) {
}
