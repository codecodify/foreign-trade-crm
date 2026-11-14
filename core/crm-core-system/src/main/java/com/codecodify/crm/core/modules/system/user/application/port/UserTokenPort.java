package com.codecodify.crm.core.modules.system.user.application.port;

import java.time.Instant;
import java.util.Collection;
import java.util.Set;

/**
 * 用户登录会话端口：负责判断在线状态及吊销会话。
 * 未接入认证实现时视为无人在线、吊销为空操作；实现方需与用户禁用、改密、强制下线在同一事务内执行，
 * 并记录操作人与时间。
 */
public interface UserTokenPort {

    /** 在线查询使用普通读，判断是否存在有效会话。 */
    boolean hasActiveToken(long userId);

    /** 删除用户前加锁实时检查是否存在有效会话；调用方须在同一事务内先锁定用户行。 */
    boolean hasActiveTokenForUpdate(long userId);

    /** 返回给定 ID 中存在有效会话的子集；null/空集合返回空集合。 */
    Set<Long> filterOnlineUserIds(Collection<Long> userIds);

    /** 吊销用户的全部会话（逻辑删除），要求幂等；在调用方事务内执行并写入审计操作者与时刻。 */
    void revokeAll(long userId, long operator, Instant now);
}
