package com.codecodify.crm.core.modules.system.user.application.port;

import java.util.Collection;
import java.util.Set;

/**
 * 用户登录会话端口：在线判断与会话吊销的唯一入口，由认证子域在落地后注册唯一实现。
 * 零实现阶段视为无人持有会话：在线查询恒为 false、吊销为空操作；
 * 实现必须与用户禁用、改密、强制下线处于同一数据库事务。
 */
public interface UserTokenPort {

    /** 用户是否存在未删除、未过期的有效会话。 */
    boolean hasActiveToken(long userId);

    /** 返回给定 ID 中存在有效会话的子集；null/空集合返回空集合。 */
    Set<Long> filterOnlineUserIds(Collection<Long> userIds);

    /** 吊销用户的全部会话（逻辑删除），要求幂等；在调用方事务内执行。 */
    void revokeAll(long userId);
}
