package com.codecodify.crm.core.modules.system.api.user;

import java.time.LocalTime;
import java.time.ZoneId;

/**
 * 指定日期的工作时间段：起止时间取个人配置或全局默认配置，时区统一使用系统配置时区。
 *
 * @param start      开始时刻（含）
 * @param end        结束时刻（不含），要求 start &lt; end 且不跨夜
 * @param zoneId     系统配置的时区，不要用调用方服务器默认时区替代
 * @param overridden true 表示使用了个人排班覆盖，false 表示沿用全局配置
 */
public record WorkTimeRangeDto(
        LocalTime start, LocalTime end, ZoneId zoneId, boolean overridden) {
}
