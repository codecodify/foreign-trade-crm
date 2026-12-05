package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.math.BigDecimal;

/**
 * 询盘概览卡片。比率均为百分数（如 62.50 表示 62.50%），分母为 0 时为空。
 */
public record InquiryOverviewView(
        long createdCount,
        long ignoredCount,
        long effectiveInquiryCount,
        long validCount,
        BigDecimal validRate,
        long convertedCount,
        BigDecimal conversionRate,
        long repliedCount,
        BigDecimal avgFirstReplySeconds,
        BigDecimal avgFirstReplyHours) {
}
