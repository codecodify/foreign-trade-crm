package com.codecodify.crm.core.modules.system.user.adapter.api;

import com.codecodify.crm.core.modules.system.api.user.OnlineStatusApi;
import com.codecodify.crm.core.modules.system.api.user.WorkSchedule;
import com.codecodify.crm.core.modules.system.api.user.WorkTimeRangeDto;
import com.codecodify.crm.core.modules.system.user.application.OnlineStatusService;
import com.codecodify.crm.core.modules.system.user.application.dto.WorkScheduleView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** 在线状态公开 API 实现；工作时间范围与配置时区由应用服务组装。 */
@Service
@RequiredArgsConstructor
public class OnlineStatusApiImpl implements OnlineStatusApi {

    /** 在线与工作时间应用服务。 */
    private final OnlineStatusService onlineStatusService;

    /** 判断用户是否启用且存在有效会话。 */
    @Override
    public boolean isOnline(long userId) {
        return onlineStatusService.isOnline(userId);
    }

    /** 返回给定 ID 中当前在线的用户 ID 集合（不可变）。 */
    @Override
    public Set<Long> getOnlineUserIds(Collection<Long> userIds) {
        return Set.copyOf(onlineStatusService.getOnlineUserIds(userIds));
    }

    /** 查询用户工作时间段；date 参数保留给按日期排班扩展使用。 */
    @Override
    public WorkTimeRangeDto getWorkTimeRange(long userId, LocalDate date) {
        var range = onlineStatusService.getWorkTimeRange(userId);
        return new WorkTimeRangeDto(range.start(), range.end(), range.zoneId(), range.overridden());
    }

    /** 判断时刻是否在用户工作时间内。 */
    @Override
    public boolean isInWorkTime(long userId, Instant instant) {
        return onlineStatusService.isInWorkTime(userId, instant);
    }

    /** 返回全局工作作息。 */
    @Override
    public WorkSchedule getGlobalWorkSchedule() {
        return toSchedule(onlineStatusService.getGlobalWorkSchedule());
    }

    /** 返回用户工作作息。 */
    @Override
    public WorkSchedule getWorkSchedule(long userId) {
        return toSchedule(onlineStatusService.getWorkSchedule(userId));
    }

    /** 批量返回用户工作作息（不可变映射）。 */
    @Override
    public Map<Long, WorkSchedule> getWorkSchedules(Collection<Long> userIds) {
        Map<Long, WorkSchedule> schedules = new LinkedHashMap<>();
        onlineStatusService.getWorkSchedules(userIds).forEach((userId, view) -> schedules.put(userId, toSchedule(view)));
        return Map.copyOf(schedules);
    }

    private static WorkSchedule toSchedule(WorkScheduleView view) {
        return new WorkSchedule(view.workDays(), view.zoneId(), view.start(), view.end());
    }
}
