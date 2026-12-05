package com.codecodify.crm.core.modules.inquiry.api.dto;

import java.math.BigDecimal;

/**
 * 供看板使用的询盘概览统计 DTO：指定时间区间 [startTime, endTime) 内按创建时间汇总，
 * 只包含当前登录用户数据范围内的询盘。
 *
 * @param createdCount               新建询盘数（含已忽略）
 * @param ignoredCount               其中已忽略（确认为垃圾或推销）的询盘数
 * @param validCount                 有效询盘数（未忽略且分级不是垃圾 SPAM）
 * @param convertedCount             其中已转化为线索或已关联客户的询盘数
 * @param repliedCount               其中已登记首次回复的询盘数
 * @param avgFirstReplySeconds       已回复的有效询盘（未忽略且分级不是垃圾）从创建到首次回复的平均秒数（按自然时间；没有这类询盘时为 null）
 * @param avgFirstReplyWorkingSeconds 同一批询盘按工作时间计算的平均秒数（只计各负责人工作日内的班次时间；
 *                                    负责人已删除时按全局作息计算；没有这类询盘时为 null）
 * @param workingTimeSampleCount     参与均值计算的有效已回复询盘数
 */
public record InquiryStatisticsDto(
        long createdCount,
        long ignoredCount,
        long validCount,
        long convertedCount,
        long repliedCount,
        BigDecimal avgFirstReplySeconds,
        BigDecimal avgFirstReplyWorkingSeconds,
        long workingTimeSampleCount) {
}
