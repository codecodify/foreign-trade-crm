package com.codecodify.crm.core.modules.inquiry.api;

import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryDto;
import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryStatisticsDto;

import java.time.Instant;
import java.util.Optional;

/**
 * 外贸询盘跨模块只读查询接口（供下游数据看板 statistics 等模块调用）。
 */
public interface InquiryApi {

    /** 按主键查询未删除的外贸询盘；不存在或已删除时返回 {@link Optional#empty()}。 */
    Optional<InquiryDto> getInquiry(long id);

    /**
     * 供看板统计：汇总指定时间区间 [startTime, endTime) 内新建的询盘（按创建时间），
     * 平均首次响应时长只统计有效询盘（未忽略且分级不是垃圾），同时给出自然时间与工作时间（只计各负责人工作日内的班次时间）两个口径。
     * 结果只包含当前登录用户在 {@code inquiry:inquiry:query} 数据范围内的询盘；
     * 当前用户不具备该功能权限时，查询会被数据权限拦截器拒绝。
     *
     * @param startTime 区间开始（含）
     * @param endTime   区间结束（不含），必须晚于 startTime
     */
    default InquiryStatisticsDto getStatistics(Instant startTime, Instant endTime) {
        throw new UnsupportedOperationException("getStatistics 未实现");
    }
}
