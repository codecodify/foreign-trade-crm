package com.codecodify.crm.core.modules.system.auth.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginCommand;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginLogPageQuery;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginLogPageView;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginResult;
import com.codecodify.crm.core.modules.system.auth.application.dto.StoredToken;
import com.codecodify.crm.core.modules.system.auth.application.dto.TokenEntry;
import com.codecodify.crm.core.modules.system.auth.application.port.LoginLogStore;
import com.codecodify.crm.core.modules.system.auth.application.port.TokenStore;
import com.codecodify.crm.core.modules.system.role.application.RolePermissionService;
import com.codecodify.crm.core.modules.system.role.application.dto.EffectivePermissions;
import com.codecodify.crm.core.modules.system.support.password.BcryptPasswordInput;
import com.codecodify.crm.core.modules.system.support.status.EnableStatus;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCredential;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * 认证应用服务：账号密码登录、登出、Token 校验与滑动续期。
 * 登录失败对外统一返回“用户名或密码错误”，不暴露账号是否存在；内部日志仅记录标准原因码，
 * 绝不记录密码或明文 Token。登录建会话与用户锁定/禁用在同一事务内串行执行。
 */
@Service
@RequiredArgsConstructor
public class AuthApplicationService {

    private final TokenStore tokens;
    private final LoginLogStore loginLog;
    private final UserQueryPort userQueries;
    private final RolePermissionService rolePermission;
    private final LoginFailureLockService failureLock;
    private final PasswordEncoder passwordEncoder;
    private final SecurityProperties properties;
    private final Clock clock;
    private final SystemWriteTransactions writeTransactions;

    /**
     * 账号密码登录。失败统一抛 AUTH_LOGIN_FAILED（HTTP 401），具体原因只写入登录日志。
     * 成功在同一事务内锁定用户行、复核状态并建立会话，避免与禁用竞争签发出失效会话。
     */
    public LoginResult login(LoginCommand command) {
        BcryptPasswordInput.require(command.password(), "password");
        Instant now = clock.instant();
        String username = command.username();
        UserCredential credential = userQueries.findCredentialByUsername(username)
                .orElseThrow(() -> {
                    logFailure(username, command, now, "user_not_found");
                    return new BusinessException(SystemErrorCodes.AUTH_LOGIN_FAILED);
                });
        if (failureLock.isBlocked(credential.id(), now)) {
            logFailure(username, command, now, "account_locked");
            throw new BusinessException(SystemErrorCodes.AUTH_LOGIN_FAILED);
        }
        if (!passwordEncoder.matches(command.password(), credential.passwordHash())) {
            failureLock.recordFailure(credential.id(), clock.instant());
            logFailure(username, command, now, "bad_credentials");
            throw new BusinessException(SystemErrorCodes.AUTH_LOGIN_FAILED);
        }
        LoginResult result = writeTransactions.required(() -> issueSession(credential, command, now))
                .orElseThrow(() -> {
                    failureLock.recordFailure(credential.id(), clock.instant());
                    return new BusinessException(SystemErrorCodes.AUTH_LOGIN_FAILED);
                });
        failureLock.recordSuccess(credential.id());
        return result;
    }

    /** 建会话事务：锁定用户行复核状态和已经比对的哈希，避免并发改密后签发会话。 */
    private Optional<LoginResult> issueSession(UserCredential credential, LoginCommand command, Instant now) {
        UserCredential user = userQueries.lockCredentialById(credential.id())
                .filter(candidate -> EnableStatus.isEnabled(candidate.status()))
                .orElse(null);
        if (user == null) {
            logFailure(command.username(), command, now, "user_disabled");
            return Optional.empty();
        }
        if (!Objects.equals(credential.passwordHash(), user.passwordHash())) {
            logFailure(command.username(), command, now, "credential_changed");
            return Optional.empty();
        }
        String token = UUID.randomUUID().toString();
        Instant expireTime = now.plus(properties.getTokenExpireDays(), ChronoUnit.DAYS);
        tokens.insert(new TokenEntry(user.id(), token, expireTime, now, command.ip(), command.userAgent()),
                user.id(), now);
        EffectivePermissions permissions = rolePermission.loadEffective(user.id());
        LoginUser loginUser = new LoginUser(user.id(), user.deptId(), permissions.permissions(),
                permissions.roleCodes(), user.passwordChangeRequired());
        loginLog.record(command.username(), true, command.ip(), command.userAgent(), "success", now);
        return Optional.of(new LoginResult(token, expireTime, loginUser));
    }

    /** 登出：吊销当前 Bearer 对应的会话；令牌已失效时幂等为空操作。 */
    public void logout(String rawToken) {
        Instant now = clock.instant();
        tokens.findValidByToken(rawToken, now)
                .ifPresent(stored -> tokens.revokeByToken(rawToken, stored.userId(), now));
    }

    /** 分页查询登录日志。 */
    @Transactional(readOnly = true)
    public LoginLogPageView getLoginLogPage(LoginLogPageQuery query) {
        return loginLog.queryPage(query);
    }

    /**
     * 供认证过滤器调用：无锁校验 Token、检查用户状态并加载最新权限，构造当前请求的 {@link LoginUser}。
     * 续期采用带有效条件的主键更新，不恢复已删除或已过期的会话。
     * 返回空表示令牌无效、过期或账号已禁用/删除；底层服务异常直接上抛，由过滤器转为 503。
     */
    public Optional<LoginUser> authenticate(String rawToken) {
        Instant now = clock.instant();
        return tokens.findValidByToken(rawToken, now)
                .flatMap(stored -> userQueries.findCredentialById(stored.userId())
                        .filter(user -> EnableStatus.isEnabled(user.status()))
                        .map(user -> {
                            renewIfNeeded(stored, now);
                            EffectivePermissions permissions = rolePermission.loadEffective(user.id());
                            return new LoginUser(user.id(), user.deptId(), permissions.permissions(),
                                    permissions.roleCodes(), user.passwordChangeRequired());
                        }));
    }

    /** 剩余不足阈值时滑动续期为当前时间后一个完整有效期；只更新仍有效的原会话。 */
    private void renewIfNeeded(StoredToken token, Instant now) {
        Instant threshold = now.plus(properties.getTokenRefreshThresholdDays(), ChronoUnit.DAYS);
        if (token.expireTime().isBefore(threshold)) {
            Instant newExpireTime = now.plus(properties.getTokenExpireDays(), ChronoUnit.DAYS);
            tokens.renewIfValid(token.id(), token.userId(), newExpireTime, now, now);
        }
    }

    private void logFailure(String username, LoginCommand command, Instant now, String reason) {
        loginLog.record(username, false, command.ip(), command.userAgent(), reason, now);
    }
}
