package com.codecodify.crm.core.modules.system.api.user;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.Set;

/**
 * 跨模块在线状态与工作时间查询接口。
 * 在线仅表示账号启用且存在未过期、未退出的登录会话，是否具备分配资格还需调用方结合工作时间和权限判断。
 */
public interface OnlineStatusApi {

    /** 用户启用且存在有效会话时返回 true；用户缺失、禁用或无会话均为 false。 */
    boolean isOnline(long userId);

    /** 返回给定 ID 中当前在线的子集；null/空集合返回空集合。 */
    Set<Long> getOnlineUserIds(Collection<Long> userIds);

    /**
     * 查询用户在给定日期的班次时段：个人起止覆盖全局，工作日与时区始终沿用全局配置。
     * 用户缺失或已删除时抛业务异常；是否工作日须由 {@link #isInWorkTime(long, Instant)}
     * 共同判断，不能只看 start/end。
     */
    WorkTimeRangeDto getWorkTimeRange(long userId, LocalDate date);

    /** 时刻落在配置时区的工作日且在班次 [start, end) 内时返回 true；用户缺失或已删除返回 false。 */
    boolean isInWorkTime(long userId, Instant instant);

    /** 返回全局工作作息：工作日、时区与默认班次起止。 */
    WorkSchedule getGlobalWorkSchedule();

    /**
     * 返回用户的工作作息（全局工作日与时区，加上个人覆盖或全局默认的班次起止），供按工作时间计算时长。
     * 用户缺失或已删除时抛业务异常。
     */
    WorkSchedule getWorkSchedule(long userId);

    /**
     * 批量返回用户的工作作息（以用户 ID 为键）；入参为 null 或空集合时返回空映射，
     * 不存在或已删除的用户不出现在结果中（禁用用户仍返回）。
     */
    Map<Long, WorkSchedule> getWorkSchedules(Collection<Long> userIds);
}
