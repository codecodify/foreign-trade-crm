package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Instant;

/**
 * 基础看板查询条件。
 *
 * @param startTime    统计区间开始（含）；为空时由应用服务取结束时间前 30 天
 * @param endTime      统计区间结束（不含）；为空时由应用服务取当前时刻
 * @param rankingLimit 各类排行返回的最大条数（1..100）
 */
public record DashboardQuery(Instant startTime, Instant endTime, int rankingLimit) {

    public static final int DEFAULT_RANKING_LIMIT = 10;
    public static final int MAX_RANKING_LIMIT = 100;

    public DashboardQuery {
        if (startTime != null && endTime != null && !startTime.isBefore(endTime)) {
            throw new InvalidParameterException("startTime 必须早于 endTime");
        }
        rankingLimit = Math.max(1, Math.min(MAX_RANKING_LIMIT, rankingLimit));
    }
}
