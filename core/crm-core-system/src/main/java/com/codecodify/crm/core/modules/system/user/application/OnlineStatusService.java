package com.codecodify.crm.core.modules.system.user.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.support.status.EnableStatus;
import com.codecodify.crm.core.modules.system.user.application.dto.UserView;
import com.codecodify.crm.core.modules.system.user.application.dto.WorkScheduleView;
import com.codecodify.crm.core.modules.system.user.application.dto.WorkTimeView;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import com.codecodify.crm.core.modules.system.user.application.port.UserTokenPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 在线状态与工作时间判断：在线 = 账号启用且存在有效会话，不依据访问间隔或心跳；
 * 工作时间按全局配置时区解释，个人覆盖只覆盖起止时间。
 */
@Service
@RequiredArgsConstructor
public class OnlineStatusService {

    /** 用户只读端口。 */
    private final UserQueryPort queries;
    /** 可选会话端口；未接入认证模块时视为无人在线。 */
    private final Optional<UserTokenPort> tokens;
    /** 全局工作时间配置。 */
    private final WorkTimeProperties workTimeProperties;

    /** 账号启用且存在有效会话时在线；缺失、禁用或无会话均为离线。 */
    @Transactional(readOnly = true)
    public boolean isOnline(long userId) {
        return queries.getUser(userId)
                .map(user -> EnableStatus.isEnabled(user.status())
                        && tokens.map(port -> port.hasActiveToken(userId)).orElse(false))
                .orElse(false);
    }

    /** 返回给定 ID 中启用且持有有效会话的子集。 */
    @Transactional(readOnly = true)
    public Set<Long> getOnlineUserIds(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Set.of();
        }
        Set<Long> distinct = Set.copyOf(userIds);
        Set<Long> enabled = queries.findEnabledIds(distinct);
        if (enabled.isEmpty()) {
            return Set.of();
        }
        Set<Long> withTokens = tokens.map(port -> port.filterOnlineUserIds(enabled)).orElse(Set.of());
        Set<Long> result = new HashSet<>(withTokens);
        result.retainAll(enabled);
        return Set.copyOf(result);
    }

    /** 查询用户班次时段；用户缺失或已删除时抛业务异常。 */
    @Transactional(readOnly = true)
    public WorkTimeView getWorkTimeRange(long userId) {
        var user = queries.getUser(userId)
                .orElseThrow(() -> new BusinessException(SystemErrorCodes.USER_NOT_FOUND));
        if (user.workStartTime() != null) {
            return new WorkTimeView(user.workStartTime(), user.workEndTime(),
                    workTimeProperties.getZoneId(), true);
        }
        return new WorkTimeView(workTimeProperties.getStart(), workTimeProperties.getEnd(),
                workTimeProperties.getZoneId(), false);
    }

    /** 时刻落在配置时区的工作日且在班次 [start, end) 内；用户缺失或禁用返回 false。 */
    @Transactional(readOnly = true)
    public boolean isInWorkTime(long userId, Instant instant) {
        var user = queries.getUser(userId).orElse(null);
        if (user == null || !EnableStatus.isEnabled(user.status())) {
            return false;
        }
        ZoneId zoneId = workTimeProperties.getZoneId();
        LocalDate date = instant.atZone(zoneId).toLocalDate();
        if (!workTimeProperties.getWorkDays().contains(date.getDayOfWeek())) {
            return false;
        }
        LocalTime start = user.workStartTime() != null ? user.workStartTime() : workTimeProperties.getStart();
        LocalTime end = user.workEndTime() != null ? user.workEndTime() : workTimeProperties.getEnd();
        LocalTime time = instant.atZone(zoneId).toLocalTime();
        return !time.isBefore(start) && time.isBefore(end);
    }

    /** 全局工作作息：工作日、时区与默认班次起止。 */
    @Transactional(readOnly = true)
    public WorkScheduleView getGlobalWorkSchedule() {
        return new WorkScheduleView(workTimeProperties.getWorkDays(), workTimeProperties.getZoneId(),
                workTimeProperties.getStart(), workTimeProperties.getEnd());
    }

    /** 用户工作作息：工作日与时区沿用全局配置，班次起止优先取个人覆盖；用户缺失或已删除时抛业务异常。 */
    @Transactional(readOnly = true)
    public WorkScheduleView getWorkSchedule(long userId) {
        var user = queries.getUser(userId)
                .orElseThrow(() -> new BusinessException(SystemErrorCodes.USER_NOT_FOUND));
        return toWorkSchedule(user.workStartTime(), user.workEndTime());
    }

    /** 批量查询用户工作作息（以用户 ID 为键）；不存在或已删除的用户不出现在结果中，禁用用户仍返回。 */
    @Transactional(readOnly = true)
    public Map<Long, WorkScheduleView> getWorkSchedules(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, WorkScheduleView> schedules = new LinkedHashMap<>();
        for (UserView user : queries.getUsers(userIds)) {
            schedules.put(user.id(), toWorkSchedule(user.workStartTime(), user.workEndTime()));
        }
        return Map.copyOf(schedules);
    }

    private WorkScheduleView toWorkSchedule(LocalTime workStartTime, LocalTime workEndTime) {
        return new WorkScheduleView(
                workTimeProperties.getWorkDays(),
                workTimeProperties.getZoneId(),
                workStartTime != null ? workStartTime : workTimeProperties.getStart(),
                workStartTime != null ? workEndTime : workTimeProperties.getEnd());
    }
}
