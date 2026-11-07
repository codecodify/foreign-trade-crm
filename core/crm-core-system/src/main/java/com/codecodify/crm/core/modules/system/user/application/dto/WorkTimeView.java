package com.codecodify.crm.core.modules.system.user.application.dto;

import java.time.LocalTime;
import java.time.ZoneId;

/**
 * 班次时段的应用内视图：起止时间来自个人覆盖或全局配置，时区始终为全局配置时区。
 *
 * @param start      班次开始时刻（含）
 * @param end        班次结束时刻（不含）
 * @param zoneId     解释日期与时刻所用的全局配置时区
 * @param overridden true 表示起止来自个人覆盖
 */
public record WorkTimeView(LocalTime start, LocalTime end, ZoneId zoneId, boolean overridden) {
}
