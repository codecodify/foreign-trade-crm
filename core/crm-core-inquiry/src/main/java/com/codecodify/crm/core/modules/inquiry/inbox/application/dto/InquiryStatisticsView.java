package com.codecodify.crm.core.modules.inquiry.inbox.application.dto;

import java.math.BigDecimal;

/**
 * 看板询盘概览统计只读视图（指定时间区间内按创建时间汇总，只含当前用户数据范围内的询盘）。
 */
public record InquiryStatisticsView(
        long createdCount,
        long ignoredCount,
        long validCount,
        long convertedCount,
        long repliedCount,
        BigDecimal avgFirstReplySeconds,
        BigDecimal avgFirstReplyWorkingSeconds,
        long workingTimeSampleCount) {

    public static InquiryStatisticsView empty() {
        return new InquiryStatisticsView(0L, 0L, 0L, 0L, 0L, null, null, 0L);
    }

    /** 在自然时间均值的基础上补上按工作作息计算的均值。 */
    public InquiryStatisticsView withWorkingTimeAverage(BigDecimal avgWorkingSeconds, long sampleCount) {
        return new InquiryStatisticsView(
                createdCount, ignoredCount, validCount, convertedCount, repliedCount,
                avgFirstReplySeconds, avgWorkingSeconds, sampleCount);
    }
}
