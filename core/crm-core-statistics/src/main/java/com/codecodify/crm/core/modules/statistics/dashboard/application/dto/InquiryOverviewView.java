package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.math.BigDecimal;

/**
 * 询盘概览卡片。比率均为百分数（如 62.50 表示 62.50%），分母为 0 时为空。
 * 两个平均首次响应时长都只统计有效询盘（未忽略且分级不是垃圾）：工作时间口径只计各负责人工作日内的班次时间，自然时间口径作为对照。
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
        BigDecimal avgFirstReplyWorkingSeconds,
        BigDecimal avgFirstReplyWorkingHours,
        BigDecimal avgFirstReplySeconds,
        BigDecimal avgFirstReplyHours,
        long avgFirstReplySampleCount) {
}
