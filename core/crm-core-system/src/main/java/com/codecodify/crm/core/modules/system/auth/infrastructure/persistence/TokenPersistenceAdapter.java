package com.codecodify.crm.core.modules.system.auth.infrastructure.persistence;

import com.codecodify.crm.core.modules.system.auth.application.dto.StoredToken;
import com.codecodify.crm.core.modules.system.auth.application.dto.TokenEntry;
import com.codecodify.crm.core.modules.system.auth.application.port.LoginLogStore;
import com.codecodify.crm.core.modules.system.auth.application.port.TokenStore;
import com.codecodify.crm.core.modules.system.user.application.port.UserTokenPort;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;

/**
 * 登录会话与登录日志的 MyBatis 实现：同时实现 TokenStore、LoginLogStore 与 UserTokenPort，
 * 保证禁用用户、改密、强制下线与会话吊销在同一数据库事务内执行。
 */
@Repository
public class TokenPersistenceAdapter implements TokenStore, LoginLogStore, UserTokenPort {

    private final UserTokenMapper tokenMapper;
    private final LoginLogMapper loginLogMapper;
    private final Clock clock;

    public TokenPersistenceAdapter(UserTokenMapper tokenMapper, LoginLogMapper loginLogMapper, Clock clock) {
        this.tokenMapper = tokenMapper;
        this.loginLogMapper = loginLogMapper;
        this.clock = clock;
    }

    @Override
    public long insert(TokenEntry entry, long operator, Instant now) {
        UserTokenPO row = new UserTokenPO();
        row.setUserId(entry.userId());
        row.setToken(TokenHashes.sha256(entry.token()));
        row.setExpireTime(entry.expireTime());
        row.setLastAccessTime(entry.lastAccessTime());
        row.setIp(entry.ip());
        row.setUserAgent(entry.userAgent());
        row.setCreator(operator);
        row.setCreateTime(now);
        row.setUpdater(operator);
        row.setUpdateTime(now);
        if (tokenMapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("登录会话插入未返回有效 ID");
        }
        return row.getId();
    }

    @Override
    public Optional<StoredToken> findValidByToken(String rawToken, Instant now) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(tokenMapper.selectValidByToken(TokenHashes.sha256(rawToken), now));
    }

    @Override
    public boolean renewIfValid(long tokenId, long operator, Instant newExpireTime, Instant accessTime, Instant now) {
        Instant updateTime = now.truncatedTo(ChronoUnit.MILLIS);
        return tokenMapper.renewIfValid(tokenId, newExpireTime, accessTime, operator, updateTime, now) > 0;
    }

    @Override
    public void revokeByToken(String rawToken, long operator, Instant now) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        Instant truncated = now.truncatedTo(ChronoUnit.MILLIS);
        tokenMapper.logicalDeleteByToken(TokenHashes.sha256(rawToken), operator, truncated, truncated.toEpochMilli());
    }

    @Override
    public void revokeAllForUser(long userId, long operator, Instant now) {
        Instant truncated = now.truncatedTo(ChronoUnit.MILLIS);
        tokenMapper.logicalDeleteByUser(userId, operator, truncated, truncated.toEpochMilli());
    }

    @Override
    public boolean hasActiveToken(long userId, Instant now) {
        return tokenMapper.selectActiveId(userId, now) != null;
    }

    @Override
    public Set<Long> filterOnlineUserIds(Collection<Long> userIds, Instant now) {
        if (userIds == null || userIds.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(tokenMapper.selectOnlineUserIds(Set.copyOf(userIds), now));
    }

    @Override
    public boolean hasActiveToken(long userId) {
        return hasActiveToken(userId, clock.instant());
    }

    @Override
    public boolean hasActiveTokenForUpdate(long userId) {
        return tokenMapper.selectActiveIdForUpdate(userId, clock.instant()) != null;
    }

    @Override
    public Set<Long> filterOnlineUserIds(Collection<Long> userIds) {
        return filterOnlineUserIds(userIds, clock.instant());
    }

    @Override
    public void revokeAll(long userId, long operator, Instant now) {
        revokeAllForUser(userId, operator, now);
    }

    @Override
    public void record(String username, boolean success, String ip, String userAgent, String message, Instant now) {
        LoginLogPO row = new LoginLogPO();
        row.setUsername(username);
        row.setSuccess(success);
        row.setIp(ip);
        row.setUserAgent(userAgent);
        row.setMessage(message);
        row.setCreateTime(now.truncatedTo(ChronoUnit.MILLIS));
        loginLogMapper.insert(row);
    }
}
