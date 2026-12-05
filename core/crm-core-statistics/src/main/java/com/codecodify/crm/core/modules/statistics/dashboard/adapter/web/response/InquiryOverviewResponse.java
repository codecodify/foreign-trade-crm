package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.InquiryOverviewView;

import java.math.BigDecimal;

/**
 * 询盘概览卡片。比率均为百分数（如 62.50 表示 62.50%），分母为 0 时为空。
 * 平均首次响应时长只统计有效询盘，同时给出工作时间与自然时间两个口径（秒数与小时数）；
 * 工作时间口径只计各负责人工作日内的班次时间，{@code avgFirstReplySampleCount} 是参与计算的询盘数。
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
        BigDecimal avgFirstReplyWorkingSeconds,
        BigDecimal avgFirstReplyWorkingHours,
        BigDecimal avgFirstReplySeconds,
        BigDecimal avgFirstReplyHours,
        long avgFirstReplySampleCount) {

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
                view.avgFirstReplyWorkingSeconds(),
                view.avgFirstReplyWorkingHours(),
                view.avgFirstReplySeconds(),
                view.avgFirstReplyHours(),
                view.avgFirstReplySampleCount());
    }
}
