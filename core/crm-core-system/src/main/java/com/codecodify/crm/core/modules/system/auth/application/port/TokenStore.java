package com.codecodify.crm.core.modules.system.auth.application.port;

import com.codecodify.crm.core.modules.system.auth.application.dto.StoredToken;
import com.codecodify.crm.core.modules.system.auth.application.dto.TokenEntry;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;

/**
 * 登录会话存储契约；由认证持久化适配器实现。认证始终限定未删除且未过期；
 * 吊销统一逻辑删除；续期只以条件更新命中仍有效的原会话，不恢复已删除行。
 */
public interface TokenStore {

    /** 插入新会话并返回生成的雪花 ID；token 明文由调用方生成后传入。 */
    long insert(TokenEntry entry, long operator, Instant now);

    /** 按明文 Token 查询所属用户 ID（未删除）；仅供定位用户行以加锁，过期性在锁定后复核。 */
    Optional<Long> findUserIdByToken(String token);

    /** 加行锁当前读有效会话（未删除且未过期）；用于认证，并与吊销串行化。 */
    Optional<StoredToken> findValidByTokenForUpdate(String token, Instant now);

    /** 滑动续期：仅当会话仍未删除且未过期时更新过期与访问时刻；0 行返回 false。 */
    boolean renewIfValid(long tokenId, long operator, Instant newExpireTime, Instant accessTime, Instant now);

    /** 逻辑吊销单个会话（按明文 Token）；幂等，只影响未删除行。供登出使用。 */
    void revokeByToken(String token, long operator, Instant now);

    /** 逻辑吊销用户全部会话；幂等。 */
    void revokeAllForUser(long userId, long operator, Instant now);

    /** 用户是否存在未删除、未过期会话。 */
    boolean hasActiveToken(long userId, Instant now);

    /** 返回给定 ID 中存在未删除、未过期会话的子集；空集合返回空集合。 */
    Set<Long> filterOnlineUserIds(Collection<Long> userIds, Instant now);
}
