package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.InquiryOverviewView;

import java.math.BigDecimal;

/**
 * 询盘概览卡片。比率均为百分数（如 62.50 表示 62.50%），分母为 0 时为空。
 */
public record InquiryOverviewResponse(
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

    public static InquiryOverviewResponse from(InquiryOverviewView view) {
        return new InquiryOverviewResponse(
                view.createdCount(),
                view.ignoredCount(),
                view.effectiveInquiryCount(),
                view.validCount(),
                view.validRate(),
                view.convertedCount(),
                view.conversionRate(),
                view.repliedCount(),
                view.avgFirstReplySeconds(),
                view.avgFirstReplyHours());
    }
}
