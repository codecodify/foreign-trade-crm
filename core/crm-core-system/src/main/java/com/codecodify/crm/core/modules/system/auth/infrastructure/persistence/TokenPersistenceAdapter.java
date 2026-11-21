package com.codecodify.crm.core.modules.system.auth.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginLogPageQuery;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginLogPageView;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginLogView;
import com.codecodify.crm.core.modules.system.auth.application.dto.StoredToken;
import com.codecodify.crm.core.modules.system.auth.application.dto.TokenEntry;
import com.codecodify.crm.core.modules.system.auth.application.port.LoginLogStore;
import com.codecodify.crm.core.modules.system.auth.application.port.TokenStore;
import com.codecodify.crm.core.modules.system.support.persistence.SqlLikes;
import com.codecodify.crm.core.modules.system.user.application.port.UserTokenPort;
import lombok.RequiredArgsConstructor;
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
@RequiredArgsConstructor
public class TokenPersistenceAdapter implements TokenStore, LoginLogStore, UserTokenPort {

    private final UserTokenMapper tokenMapper;
    private final LoginLogMapper loginLogMapper;
    private final Clock clock;

    @Override
    public long insert(TokenEntry entry, long operator, Instant now) {
        UserTokenPO row = UserTokenPO.fromEntry(entry, TokenHashes.sha256(entry.token()), operator, now);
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
        loginLogMapper.insert(LoginLogPO.of(username, success, ip, userAgent, message,
                now.truncatedTo(ChronoUnit.MILLIS)));
    }

    @Override
    public LoginLogPageView queryPage(LoginLogPageQuery request) {
        LoginLogPageQuery query = request == null ? LoginLogPageQuery.defaultQuery() : request;
        String usernamePattern = SqlLikes.containsPattern(query.username());
        String ipPattern = SqlLikes.containsPattern(query.ip());
        var condition = Wrappers.<LoginLogPO>lambdaQuery()
                .apply(usernamePattern != null, "username LIKE {0} ESCAPE '\\\\'", usernamePattern)
                .apply(ipPattern != null, "ip LIKE {0} ESCAPE '\\\\'", ipPattern)
                .eq(query.success() != null, LoginLogPO::getSuccess, query.success())
                .ge(query.startTime() != null, LoginLogPO::getCreateTime, query.startTime())
                .le(query.endTime() != null, LoginLogPO::getCreateTime, query.endTime())
                .orderByDesc(LoginLogPO::getCreateTime)
                .orderByDesc(LoginLogPO::getId);
        Page<LoginLogPO> page = loginLogMapper.selectPage(Page.of(query.pageNo(), query.pageSize()), condition);
        return new LoginLogPageView(page.getTotal(), page.getRecords().stream().map(TokenPersistenceAdapter::toView).toList());
    }

    private static LoginLogView toView(LoginLogPO row) {
        return new LoginLogView(
                row.getId(),
                row.getUsername(),
                Boolean.TRUE.equals(row.getSuccess()),
                row.getIp(),
                row.getUserAgent(),
                row.getMessage(),
                row.getCreateTime());
    }
}
