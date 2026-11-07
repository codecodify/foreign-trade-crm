package com.codecodify.crm.core.modules.system.api.user;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;

/**
 * 跨模块的在线状态与工作时间契约。在线只表示账号启用且存在未删除、未过期的登录会话，
 * 不代表已具备分配资格；消费方仍须自行检查工作时间与业务权限。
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
}
