package com.codecodify.crm.core.modules.customer.dedup.adapter.web.response;

import com.codecodify.crm.core.modules.customer.dedup.application.dto.DedupCheckResult;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.DedupMatchItem;

import java.util.List;

/**
 * 客户主动查重响应 DTO（所有命中记录均已按 ALWAYS_MASKED 脱敏保护）。
 */
public record CustomerDedupCheckResponse(
        boolean blocked,
        List<BlacklistHit> blacklistHits,
        List<DuplicateItem> exactMatches,
        List<DuplicateItem> fuzzyMatches) {

    public CustomerDedupCheckResponse {
        blacklistHits = List.copyOf(blacklistHits);
        exactMatches = List.copyOf(exactMatches);
        fuzzyMatches = List.copyOf(fuzzyMatches);
    }

    public static CustomerDedupCheckResponse from(DedupCheckResult result) {
        return new CustomerDedupCheckResponse(
                result.blocked(),
                result.blacklistHits().stream()
                        .map(item -> new BlacklistHit(item.matchType(), item.maskedValue(), item.reason()))
                        .toList(),
                result.exactMatches().stream().map(DuplicateItem::from).toList(),
                result.fuzzyMatches().stream().map(DuplicateItem::from).toList());
    }

    /** 命中的黑名单摘要。 */
    public record BlacklistHit(int matchType, String maskedValue, String reason) {
    }

    /** 命中的重复或相似客户脱敏摘要。 */
    public record DuplicateItem(
            String customerId,
            String customerName,
            String ownershipState,
            String ownerNickname,
            String deptName,
            String matchedDimension,
            String maskedMatchedValue) {

        public static DuplicateItem from(DedupMatchItem item) {
            return new DuplicateItem(
                    Long.toString(item.customerId()),
                    item.customerName(),
                    item.ownershipState(),
                    item.ownerNickname(),
                    item.deptName(),
                    item.matchedDimension(),
                    item.maskedMatchedValue());
        }
    }
}
