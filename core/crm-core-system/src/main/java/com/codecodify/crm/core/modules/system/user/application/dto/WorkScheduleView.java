package com.codecodify.crm.core.modules.system.user.application.dto;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Set;

/**
 * 用户工作作息的应用内视图：全局工作日与时区，加上个人覆盖或全局默认的班次起止（个人覆盖只覆盖班次起止）。
 *
 * @param workDays 工作日
 * @param zoneId   解释日期与时刻的全局配置时区
 * @param start    班次开始时刻（含）
 * @param end      班次结束时刻（不含）
 */
public record WorkScheduleView(Set<DayOfWeek> workDays, ZoneId zoneId, LocalTime start, LocalTime end) {

    public WorkScheduleView {
        workDays = workDays == null ? Set.of() : Set.copyOf(workDays);
    }
}
