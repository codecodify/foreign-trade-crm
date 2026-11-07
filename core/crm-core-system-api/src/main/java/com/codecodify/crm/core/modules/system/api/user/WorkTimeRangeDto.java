package com.codecodify.crm.core.modules.system.api.user;

import java.time.LocalTime;
import java.time.ZoneId;

/**
 * 给定日期的班次时段快照：起止时间来自个人覆盖或全局配置，时区始终为全局配置时区。
 *
 * @param start     班次开始时刻（含）
 * @param end       班次结束时刻（不含），要求 start &lt; end 且不跨夜
 * @param zoneId    解释日期与时刻所用的配置时区，不由消费方的服务器默认时区推算
 * @param overridden true 表示起止时间来自个人覆盖，false 表示跟随全局
 */
public record WorkTimeRangeDto(
        LocalTime start, LocalTime end, ZoneId zoneId, boolean overridden) {
}
