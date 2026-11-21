package com.codecodify.crm.core.modules.customer.dedup.application.dto;

import java.util.List;

/**
 * 客户查重完整结果：包含是否阻止建档标志、黑名单命中列表、精确重复列表与模糊相似列表。
 */
public record DedupCheckResult(
        boolean blocked,
        List<BlacklistHitItem> blacklistHits,
        List<DedupMatchItem> exactMatches,
        List<DedupMatchItem> fuzzyMatches) {

    public DedupCheckResult {
        blacklistHits = List.copyOf(blacklistHits);
        exactMatches = List.copyOf(exactMatches);
        fuzzyMatches = List.copyOf(fuzzyMatches);
    }

    /** 命中的建档黑名单条目摘要。 */
    public record BlacklistHitItem(int matchType, String maskedValue, String reason) {
    }
}
