package com.codecodify.crm.core.modules.system.api.user;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Objects;
import java.util.Set;

/**
 * 一个用户的工作作息：全局工作日与时区，加上个人覆盖或全局默认的班次起止（个人覆盖只覆盖班次起止）。
 * 内聚“两个时刻之间落在工作时间内的秒数”的计算，供需要按工作时间统计时长的业务模块使用。
 *
 * @param workDays 工作日；非工作日不计入工作时间
 * @param zoneId   解释日期与时刻的时区（全局配置，不要用调用方服务器默认时区替代）
 * @param start    每个工作日的班次开始时刻（含）
 * @param end      每个工作日的班次结束时刻（不含），须晚于 start 且不跨夜
 */
public record WorkSchedule(Set<DayOfWeek> workDays, ZoneId zoneId, LocalTime start, LocalTime end) {

    public WorkSchedule {
        workDays = workDays == null ? Set.of() : Set.copyOf(workDays);
        Objects.requireNonNull(zoneId, "zoneId 不能为空");
        Objects.requireNonNull(start, "班次开始时间不能为空");
        Objects.requireNonNull(end, "班次结束时间不能为空");
        if (!start.isBefore(end)) {
            throw new InvalidParameterException("班次开始时间必须早于结束时间，不支持跨夜");
        }
    }

    /**
     * 计算从 from 到 to 之间落在工作日班次内的秒数：逐日截取 [from, to) 与当天班次 [start, end) 的重叠部分再求和，
     * 周末等非工作日、午休外的下班时间全部不计。to 不晚于 from 时返回 0。
     */
    public long workingSecondsBetween(Instant from, Instant to) {
        Objects.requireNonNull(from, "from 不能为空");
        Objects.requireNonNull(to, "to 不能为空");
        if (!from.isBefore(to)) {
            return 0L;
        }
        long seconds = 0L;
        ZonedDateTime cursor = from.atZone(zoneId);
        ZonedDateTime limit = to.atZone(zoneId);
        while (cursor.isBefore(limit)) {
            LocalDate date = cursor.toLocalDate();
            if (workDays.contains(date.getDayOfWeek())) {
                ZonedDateTime shiftStart = date.atTime(start).atZone(zoneId);
                ZonedDateTime shiftEnd = date.atTime(end).atZone(zoneId);
                ZonedDateTime segmentStart = cursor.isAfter(shiftStart) ? cursor : shiftStart;
                if (segmentStart.isBefore(shiftEnd)) {
                    ZonedDateTime segmentEnd = limit.isBefore(shiftEnd) ? limit : shiftEnd;
                    if (segmentStart.isBefore(segmentEnd)) {
                        seconds += Duration.between(segmentStart, segmentEnd).getSeconds();
                    }
                }
            }
            cursor = date.plusDays(1).atStartOfDay(zoneId);
        }
        return seconds;
    }
}
