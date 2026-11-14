package com.codecodify.crm.core.modules.system.auth.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginCommand;
import com.codecodify.crm.core.modules.system.auth.application.dto.StoredToken;
import com.codecodify.crm.core.modules.system.auth.application.dto.TokenEntry;
import com.codecodify.crm.core.modules.system.auth.application.port.LoginLogStore;
import com.codecodify.crm.core.modules.system.auth.application.port.TokenStore;
import com.codecodify.crm.core.modules.system.role.application.RolePermissionService;
import com.codecodify.crm.core.modules.system.role.application.dto.EffectivePermissions;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCredential;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 登录/登出与认证逻辑单元测试（使用 Mock 端口），覆盖账号枚举防护、失败锁定、并发禁用及续期边界。 */
class AuthApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-07T00:00:00Z");
    private static final LoginCommand COMMAND = new LoginCommand("alice", "secret1", "127.0.0.1", "agent");

    private final TokenStore tokens = mock(TokenStore.class);
    private final LoginLogStore loginLog = mock(LoginLogStore.class);
    private final UserQueryPort userQueries = mock(UserQueryPort.class);
    private final RolePermissionService rolePermission = mock(RolePermissionService.class);
    private final LoginFailureLockService failureLock = mock(LoginFailureLockService.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final SecurityProperties properties = new SecurityProperties();
    private final SystemWriteTransactions writeTransactions = mock(SystemWriteTransactions.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private AuthApplicationService service;

    @BeforeEach
    void setUp() {
        // 让事务模板包装直接执行回调，聚焦认证业务逻辑。
        when(writeTransactions.required(any())).thenAnswer(invocation -> invocation.getArgument(0, java.util.function.Supplier.class).get());
        service = new AuthApplicationService(tokens, loginLog, userQueries, rolePermission, failureLock,
                passwordEncoder, properties, clock, writeTransactions);
    }

    private UserCredential credential(long id, int status) {
        return new UserCredential(id, "hash", status, 100L, false);
    }

    @Test
    void loginSuccessIssuesTokenLoadsPermissionsAndLogsSuccess() {
        when(userQueries.findCredentialByUsername("alice")).thenReturn(Optional.of(credential(7L, 0)));
        when(passwordEncoder.matches("secret1", "hash")).thenReturn(true);
        when(userQueries.lockCredentialById(7L)).thenReturn(Optional.of(credential(7L, 0)));
        when(tokens.insert(any(TokenEntry.class), eq(7L), eq(NOW))).thenReturn(555L);
        when(rolePermission.loadEffective(7L))
                .thenReturn(new EffectivePermissions(Set.of("BOSS"), Set.of("system:dept:query")));

        var result = service.login(COMMAND);

        assertThat(result.token()).isNotBlank();
        assertThat(result.userInfo().id()).isEqualTo(7L);
        assertThat(result.userInfo().permissions()).containsExactly("system:dept:query");
        assertThat(result.expireTime()).isEqualTo(NOW.plus(properties.getTokenExpireDays(), java.time.temporal.ChronoUnit.DAYS));
        verify(failureLock).recordSuccess(7L);
        verify(loginLog).record(eq("alice"), eq(true), any(), any(), eq("success"), eq(NOW));
    }

    @Test
    void wrongPasswordFailsUniformlyAndCountsAndLogsWithoutLeaking() {
        when(userQueries.findCredentialByUsername("alice")).thenReturn(Optional.of(credential(7L, 0)));
        when(passwordEncoder.matches("secret1", "hash")).thenReturn(false);

        assertThatThrownBy(() -> service.login(COMMAND))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.AUTH_LOGIN_FAILED));
        verify(failureLock).recordFailure(7L, NOW);
        verify(loginLog).record(eq("alice"), eq(false), any(), any(), eq("bad_credentials"), eq(NOW));
        verify(tokens, never()).insert(any(), anyLong(), any());
    }

    @Test
    void unknownAccountFailsUniformly() {
        when(userQueries.findCredentialByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginCommand("ghost", "x", "ip", "ua")))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.AUTH_LOGIN_FAILED));
        verifyNoInteractions(failureLock, passwordEncoder, tokens);
    }

    @Test
    void lockedAccountIsRejectedBeforeCheckingPassword() {
        when(userQueries.findCredentialByUsername("alice")).thenReturn(Optional.of(credential(7L, 0)));
        when(failureLock.isBlocked(7L, NOW)).thenReturn(true);
        assertThatThrownBy(() -> service.login(COMMAND))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.AUTH_LOGIN_FAILED));
        verifyNoInteractions(passwordEncoder, tokens);
        verify(failureLock, never()).recordFailure(anyLong(), any());
    }

    @Test
    void disableRaceAfterLockingUserRowFailsAndCounts() {
        when(userQueries.findCredentialByUsername("alice")).thenReturn(Optional.of(credential(7L, 0)));
        when(passwordEncoder.matches("secret1", "hash")).thenReturn(true);
        when(userQueries.lockCredentialById(7L)).thenReturn(Optional.of(credential(7L, 1)));

        assertThatThrownBy(() -> service.login(COMMAND))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.AUTH_LOGIN_FAILED));
        verify(tokens, never()).insert(any(), anyLong(), any());
        verify(failureLock).recordFailure(7L, NOW);
    }

    @Test
    void authenticateReturnsSnapshotForValidTokenAndRenewsNearExpiry() {
        Instant nearExpiry = NOW.plus(properties.getTokenRefreshThresholdDays(), java.time.temporal.ChronoUnit.DAYS).minusSeconds(60);
        when(tokens.findValidByToken("tok", NOW))
                .thenReturn(Optional.of(new StoredToken(555L, 7L, nearExpiry, NOW)));
        when(userQueries.findCredentialById(7L)).thenReturn(Optional.of(credential(7L, 0)));
        when(rolePermission.loadEffective(7L))
                .thenReturn(new EffectivePermissions(Set.of("BOSS"), Set.of("system:dept:query")));

        Optional<LoginUser> result = service.authenticate("tok");

        assertThat(result).isPresent();
        assertThat(result.get().permissions()).containsExactly("system:dept:query");
        verify(tokens).renewIfValid(eq(555L), eq(7L), any(), eq(NOW), eq(NOW));
    }

    @Test
    void authenticateRejectsDisabledUserAndUnknownToken() {
        when(tokens.findValidByToken("tok", NOW))
                .thenReturn(Optional.of(new StoredToken(555L, 7L, NOW.plusSeconds(3600), NOW)));
        when(userQueries.findCredentialById(7L)).thenReturn(Optional.of(credential(7L, 1)));
        assertThat(service.authenticate("tok")).isEmpty();

        when(tokens.findValidByToken("bad", NOW)).thenReturn(Optional.empty());
        assertThat(service.authenticate("bad")).isEmpty();
    }

    @Test
    void logoutRevokesThePresentedTokenIdempotently() {
        when(tokens.findValidByToken("tok", NOW))
                .thenReturn(Optional.of(new StoredToken(555L, 7L, NOW.plusSeconds(3600), NOW)));
        service.logout("tok");
        verify(tokens).revokeByToken("tok", 7L, NOW);

        when(tokens.findValidByToken("gone", NOW)).thenReturn(Optional.empty());
        service.logout("gone");
        verify(tokens, never()).revokeByToken(eq("gone"), anyLong(), any());
    }

    @Test
    void tokenEntryCapturesSessionFacts() {
        when(userQueries.findCredentialByUsername("alice")).thenReturn(Optional.of(credential(7L, 0)));
        when(passwordEncoder.matches("secret1", "hash")).thenReturn(true);
        when(userQueries.lockCredentialById(7L)).thenReturn(Optional.of(credential(7L, 0)));
        when(rolePermission.loadEffective(7L)).thenReturn(new EffectivePermissions(Set.of(), Set.of()));

        service.login(COMMAND);

        ArgumentCaptor<TokenEntry> captor = ArgumentCaptor.forClass(TokenEntry.class);
        verify(tokens).insert(captor.capture(), eq(7L), eq(NOW));
        assertThat(captor.getValue().userId()).isEqualTo(7L);
        assertThat(captor.getValue().ip()).isEqualTo("127.0.0.1");
        assertThat(captor.getValue().userAgent()).isEqualTo("agent");
    }

    @Test
    void loginFailureLogDoesNotCarryPlaintextPasswordOrToken() {
        when(userQueries.findCredentialByUsername("alice")).thenReturn(Optional.of(credential(7L, 0)));
        when(passwordEncoder.matches("secret1", "hash")).thenReturn(false);

        assertThatThrownBy(() -> service.login(COMMAND)).isInstanceOf(BusinessException.class);
        ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        verify(loginLog).record(anyString(), eq(false), any(), any(), message.capture(), any());
        assertThat(message.getValue()).doesNotContain("secret1");
    }

    @Test
    void overlongPasswordIsRejectedBeforeDatabaseLookupOrBcrypt() {
        assertThatThrownBy(() -> service.login(new LoginCommand("alice", "密".repeat(25), "ip", "ua")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("72 字节");
        verifyNoInteractions(userQueries, passwordEncoder, failureLock, tokens);
    }
}
