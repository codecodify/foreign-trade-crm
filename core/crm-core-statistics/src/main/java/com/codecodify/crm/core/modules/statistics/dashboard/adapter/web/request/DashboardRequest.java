package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.request;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.DashboardQuery;

import java.time.Instant;
import java.time.format.DateTimeParseException;

/**
 * 基础看板 HTTP 查询参数（时间均为 ISO-8601 时刻，如 2026-11-01T00:00:00Z）。
 */
public record DashboardRequest(String startTime, String endTime, Integer rankingLimit) {

    public static final DashboardRequest DEFAULT = new DashboardRequest(null, null, null);

    /** 未传的时间保持为空，由应用服务补默认值；时间格式不合法时直接报参数错误。 */
    public DashboardQuery toQuery() {
        return new DashboardQuery(
                parseInstant(startTime, "startTime"),
                parseInstant(endTime, "endTime"),
                rankingLimit == null ? DashboardQuery.DEFAULT_RANKING_LIMIT : rankingLimit);
    }

    private static Instant parseInstant(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Instant.parse(raw.trim());
        } catch (DateTimeParseException _) {
            throw new InvalidParameterException(field + " 必须是 ISO-8601 时刻，如 2026-11-01T00:00:00Z");
        }
    }
}
