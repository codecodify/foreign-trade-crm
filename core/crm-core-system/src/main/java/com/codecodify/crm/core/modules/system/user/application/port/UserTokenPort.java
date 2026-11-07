package com.codecodify.crm.core.modules.system.user.application.port;

import java.time.Instant;
import java.util.Collection;
import java.util.Set;

/**
 * 用户登录会话端口：在线判断与会话吊销的唯一入口，由认证子域在落地后注册唯一实现。
 * 零实现阶段视为无人持有会话：在线查询恒为 false、吊销为空操作；
 * 实现必须与用户禁用、改密、强制下线处于同一数据库事务，并记录真实操作者与时刻。
 */
public interface UserTokenPort {

    /** 在线查询使用普通读，判断是否存在有效会话。 */
    boolean hasActiveToken(long userId);

    /** 删除保护使用有界当前读。调用方须在同一事务内先锁定用户行。 */
    boolean hasActiveTokenForUpdate(long userId);

    /** 返回给定 ID 中存在有效会话的子集；null/空集合返回空集合。 */
    Set<Long> filterOnlineUserIds(Collection<Long> userIds);

    /** 吊销用户的全部会话（逻辑删除），要求幂等；在调用方事务内执行并写入审计操作者与时刻。 */
    void revokeAll(long userId, long operator, Instant now);
}
