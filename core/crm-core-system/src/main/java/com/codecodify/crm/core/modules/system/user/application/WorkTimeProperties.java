package com.codecodify.crm.core.modules.system.user.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.beans.factory.InitializingBean;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.Set;

/**
 * 全局工作时间配置（crm.system.work-time）。个人覆盖只覆盖起止时间，
 * 工作日与时区始终沿用本配置；日期与时刻按 zoneId 解释，不使用服务器默认时区。
 */
@ConfigurationProperties(prefix = "crm.system.work-time")
public class WorkTimeProperties implements InitializingBean {

    /** 全局上班时间。 */
    private LocalTime start = LocalTime.of(9, 0);
    /** 全局下班时间。 */
    private LocalTime end = LocalTime.of(18, 0);
    /** 工作日集合，默认周一至周五。 */
    private Set<DayOfWeek> workDays = EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY);
    /** 解释日期与时刻的时区。 */
    private ZoneId zoneId = ZoneId.of("Asia/Shanghai");

    /** 绑定完成后立即校验，配置错误在启动时失败，不影响运行中的班次判断。 */
    @Override
    public void afterPropertiesSet() {
        if (start == null || end == null || start.getNano() != 0 || end.getNano() != 0 || !start.isBefore(end)) {
            throw new IllegalArgumentException("crm.system.work-time 起止须非空、精确到秒且 start < end，不支持跨夜");
        }
        if (workDays == null || zoneId == null) {
            throw new IllegalArgumentException("crm.system.work-time 的 work-days 和 zone-id 不能为空");
        }
        workDays = Set.copyOf(workDays);
    }

    public LocalTime getStart() {
        return start;
    }

    public void setStart(LocalTime start) {
        this.start = start;
    }

    public LocalTime getEnd() {
        return end;
    }

    public void setEnd(LocalTime end) {
        this.end = end;
    }

    public Set<DayOfWeek> getWorkDays() {
        return Set.copyOf(workDays);
    }

    public void setWorkDays(Set<DayOfWeek> workDays) {
        this.workDays = workDays == null ? null : Set.copyOf(workDays);
    }

    public ZoneId getZoneId() {
        return zoneId;
    }

    public void setZoneId(ZoneId zoneId) {
        this.zoneId = zoneId;
    }
}
