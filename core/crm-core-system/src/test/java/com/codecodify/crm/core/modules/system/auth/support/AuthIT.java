package com.codecodify.crm.core.modules.system.auth.support;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.user.OnlineStatusApi;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.auth.application.AuthApplicationService;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginCommand;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginResult;
import com.codecodify.crm.core.modules.system.auth.infrastructure.persistence.TokenHashes;
import com.codecodify.crm.core.modules.system.dept.application.DeptApplicationService;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptCreateCommand;
import com.codecodify.crm.core.modules.system.security.SecurityCurrentUserAccessor;
import com.codecodify.crm.core.modules.system.security.TokenAuthentication;
import com.codecodify.crm.core.modules.system.user.application.UserApplicationService;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand;
import com.codecodify.crm.core.modules.system.user.infrastructure.persistence.UserMapper;
import com.codecodify.crm.testing.system.DeptItApplication;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;

/**
 * 真实 MySQL 8.0 集成验证：迁移、登录/锁定、Token 生命周期、禁用/改密/强制下线同事务吊销、
 * 在线状态、真实审计身份、并发竞争。使用本次新建的 crm_auth_it_ 专用库。
 */
@SpringBootTest(classes = {DeptItApplication.class, AuthIT.PaginationConfiguration.class},
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.datasource.url=${crm.auth-it.url}",
                "crm.system.security.admin-initial-password=Admin@Init1"})
@ActiveProfiles("mysql-it")
@ContextConfiguration(initializers = AuthItDatabaseInitializer.class)
class AuthIT {

    @Autowired AuthApplicationService authService;
    @Autowired UserApplicationService userService;
    @Autowired DeptApplicationService deptService;
    @Autowired UserApi userApi;
    @Autowired OnlineStatusApi onlineStatusApi;
    @MockitoSpyBean PasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired UserMapper userMapper;
    @Autowired DataSource dataSource;
    @Autowired AuthTestDatabase ownedDatabase;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired com.codecodify.crm.core.modules.system.role.application.RolePermissionService rolePermission;
    @Autowired com.codecodify.crm.core.modules.system.api.role.RoleApi roleApi;

    @AfterEach
    void cleanup() throws Exception {
        SecurityContextHolder.clearContext();
        ownedDatabase.cleanup(dataSource);
    }

    private long createUser(String username, String password) {
        return userService.createUser(new UserCreateCommand(username, password, "员工-" + username,
                null, null, null, null, null, null, 0, null)).id();
    }

    @Test
    void migrationCreatesSessionAndRbacTablesWithSeededRoles() {
        Integer roles = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_role WHERE deleted_millis = 0", Integer.class);
        assertThat(roles).isEqualTo(5);
        Integer menus = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_menu WHERE deleted_millis = 0", Integer.class);
        assertThat(menus).isGreaterThanOrEqualTo(10);
        Integer bossMenus = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_role_menu rm JOIN sys_role r ON r.id = rm.role_id WHERE r.code = 'BOSS' AND rm.deleted_millis = 0",
                Integer.class);
        assertThat(bossMenus).isGreaterThanOrEqualTo(9);
    }

    @Test
    void adminIsProvisionedWithChangeRequiredFlagAndBossRole() {
        Long adminId = userMapper.selectActiveIdByUsername("admin");
        assertThat(adminId).isNotNull();
        var row = jdbcTemplate.queryForMap("SELECT password_change_required, status FROM sys_user WHERE id = ?", adminId);
        assertThat(row.get("password_change_required")).isEqualTo(true);
        assertThat(row.get("status")).isEqualTo(0);
        Integer bossBindings = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_user_role ur JOIN sys_role r ON r.id = ur.role_id WHERE ur.user_id = ? AND r.code = 'BOSS' AND ur.deleted_millis = 0",
                Integer.class, adminId);
        assertThat(bossBindings).isEqualTo(1);
    }

    @Test
    void loginSuccessIssuesTokenLoadsPermissionsAndLogsWithoutSecrets() {
        long id = createUser("alice", "secret1");
        LoginResult result = authService.login(new LoginCommand("alice", "secret1", "10.0.0.1", "agent"));

        assertThat(result.token()).isNotBlank();
        assertThat(result.userInfo().id()).isEqualTo(id);
        assertThat(result.userInfo().roleCodes()).doesNotContain("BOSS");
        String storedToken = jdbcTemplate.queryForObject(
                "SELECT token FROM sys_user_token WHERE user_id = ? AND deleted_millis = 0", String.class, id);
        assertThat(storedToken).isEqualTo(TokenHashes.sha256(result.token())).isNotEqualTo(result.token());
        // 成功日志不记录明文 Token。
        String message = jdbcTemplate.queryForObject(
                "SELECT message FROM sys_login_log WHERE username = 'alice' AND success = 1 ORDER BY id DESC LIMIT 1", String.class);
        assertThat(message).doesNotContain(result.token());
    }

    @Test
    void wrongPasswordFailsUniformlyAndCountsAndLocks() {
        createUser("bob", "secret1");
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> authService.login(new LoginCommand("bob", "wrong", "ip", "ua")))
                    .isInstanceOfSatisfying(BusinessException.class,
                            ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.AUTH_LOGIN_FAILED));
        }
        // 数据库视为同一账号的大小写、重音和尾空格变体共用锁定状态。
        for (String username : List.of("bob", "BOB", "bób", "bob ")) {
            assertThatThrownBy(() -> authService.login(new LoginCommand(username, "secret1", "ip", "ua")))
                    .isInstanceOfSatisfying(BusinessException.class,
                            ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.AUTH_LOGIN_FAILED));
        }
        Integer noToken = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_user_token t JOIN sys_user u ON u.id = t.user_id WHERE u.username = 'bob'",
                Integer.class);
        assertThat(noToken).isZero();
    }

    @Test
    void unknownAccountFailsWithSameCodeAsWrongPassword() {
        assertThatThrownBy(() -> authService.login(new LoginCommand("ghost", "x", "ip", "ua")))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.AUTH_LOGIN_FAILED));
    }

    @Test
    void loginRejectsDisabledUserAndCreatesNoToken() {
        long id = createUser("carol", "secret1");
        userService.updateUserStatus(id, 1);
        assertThatThrownBy(() -> authService.login(new LoginCommand("carol", "secret1", "ip", "ua")))
                .isInstanceOf(BusinessException.class);
        Integer tokens = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_user_token WHERE user_id = ?", Integer.class, id);
        assertThat(tokens).isZero();
    }

    @Test
    void authenticateValidatesUserStateAndSlidingRenewalExtendsExpiry() {
        long id = createUser("dave", "secret1");
        LoginResult result = authService.login(new LoginCommand("dave", "secret1", "ip", "ua"));
        Instant before = readExpire(result.token());

        Optional<LoginUser> authed = authService.authenticate(result.token());
        assertThat(authed).isPresent();
        assertThat(authed.get().id()).isEqualTo(id);

        // 篡改为临近过期以触发续期，再认证后续期。
        jdbcTemplate.update("UPDATE sys_user_token SET expire_time = ? WHERE token = ?",
                java.sql.Timestamp.from(Instant.now().plusSeconds(3600)), TokenHashes.sha256(result.token()));
        authService.authenticate(result.token());
        Instant after = readExpire(result.token());
        assertThat(after).isAfter(before);
    }

    private Instant readExpire(String token) {
        java.time.LocalDateTime value = jdbcTemplate.queryForObject(
                "SELECT expire_time FROM sys_user_token WHERE token = ?",
                java.time.LocalDateTime.class, TokenHashes.sha256(token));
        return value.atZone(java.time.ZoneOffset.UTC).toInstant();
    }

    @Test
    void logoutRevokesCurrentTokenSoNextAuthenticateFails() {
        createUser("erin", "secret1");
        LoginResult result = authService.login(new LoginCommand("erin", "secret1", "ip", "ua"));
        authService.logout(result.token());
        assertThat(authService.authenticate(result.token())).isEmpty();
        Long deleted = jdbcTemplate.queryForObject(
                "SELECT deleted_millis FROM sys_user_token WHERE token = ?",
                Long.class, TokenHashes.sha256(result.token()));
        assertThat(deleted).isPositive();
    }

    @Test
    void disableUserRevokesTokensInTheSameTransactionAndOnlineFlips() {
        long id = createUser("frank", "secret1");
        LoginResult result = authService.login(new LoginCommand("frank", "secret1", "ip", "ua"));
        assertThat(onlineStatusApi.isOnline(id)).isTrue();

        userApi.disableUser(id);

        assertThat(onlineStatusApi.isOnline(id)).isFalse();
        assertThat(authService.authenticate(result.token())).isEmpty();
    }

    @Test
    void changePasswordClearsFlagAndRevokesAllTokens() {
        long id = createUser("grace", "secret1");
        LoginResult first = authService.login(new LoginCommand("grace", "secret1", "ip", "ua"));
        SecurityContextHolder.getContext().setAuthentication(
                new TokenAuthentication(new LoginUser(id, null, Set.of(), Set.of(), false)));
        userService.updateOwnPassword("secret1", "new-secret");
        SecurityContextHolder.clearContext();

        assertThat(authService.authenticate(first.token())).isEmpty();
        var row = jdbcTemplate.queryForMap("SELECT password, password_change_required FROM sys_user WHERE id = ?", id);
        assertThat(passwordEncoder.matches("new-secret", (String) row.get("password"))).isTrue();
        assertThat(row.get("password_change_required")).isEqualTo(false);
    }

    @Test
    void oldPasswordVerifiedBeforeAConcurrentChangeCannotIssueAnotherSession() throws Exception {
        String username = "password-change-race";
        String oldPassword = "race-old-secret";
        long id = createUser(username, oldPassword);
        LoginResult first = authService.login(new LoginCommand(username, oldPassword, "ip", "ua"));
        var verified = new CountDownLatch(1);
        var resumeLogin = new CountDownLatch(1);
        var pauseFirstCheck = new AtomicBoolean(true);
        doAnswer(invocation -> {
            boolean matches = (boolean) invocation.callRealMethod();
            if (matches && pauseFirstCheck.compareAndSet(true, false)) {
                verified.countDown();
                assertThat(resumeLogin.await(10, TimeUnit.SECONDS)).isTrue();
            }
            return matches;
        }).when(passwordEncoder).matches(eq(oldPassword), anyString());

        try (var pool = Executors.newSingleThreadExecutor()) {
            var racing = pool.submit(() -> authService.login(new LoginCommand(username, oldPassword, "ip", "ua")));
            try {
                assertThat(verified.await(10, TimeUnit.SECONDS)).isTrue();
                SecurityContextHolder.getContext().setAuthentication(
                        new TokenAuthentication(new LoginUser(id, null, Set.of(), Set.of(), false)));
                userService.updateOwnPassword(oldPassword, "race-new-secret");
                assertThat(authService.authenticate(first.token())).isEmpty();
            } finally {
                SecurityContextHolder.clearContext();
                resumeLogin.countDown();
            }
            assertThatThrownBy(() -> racing.get(10, TimeUnit.SECONDS))
                    .isInstanceOfSatisfying(ExecutionException.class, failure ->
                            assertThat(failure.getCause()).isInstanceOfSatisfying(BusinessException.class,
                                    error -> assertThat(error.getErrorCode()).isEqualTo(SystemErrorCodes.AUTH_LOGIN_FAILED)));
        }
        assertThat(activeSessionCount(id)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_login_log WHERE username=? AND message='credential_changed'",
                Integer.class, username)).isEqualTo(1);
        assertThat(authService.login(new LoginCommand(username, "race-new-secret", "ip", "ua")).userInfo().id())
                .isEqualTo(id);
    }

    @Test
    void deletionInAnOlderSnapshotSeesTheNewlyCommittedSession() {
        long id = createUser("session-delete-race", "secret1");
        var transaction = new TransactionTemplate(transactionManager);
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        var committed = new AtomicReference<LoginResult>();
        try (var pool = Executors.newSingleThreadExecutor()) {
            assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
                assertThat(activeSessionCount(id)).isZero();
                try {
                    committed.set(pool.submit(() -> authService.login(
                            new LoginCommand("session-delete-race", "secret1", "ip", "ua"))).get(10, TimeUnit.SECONDS));
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("等待会话提交被中断", exception);
                } catch (Exception exception) {
                    throw new AssertionError("会话未能提交", exception);
                }
                userService.deleteUser(id);
            })).isInstanceOfSatisfying(BusinessException.class,
                    error -> assertThat(error.getErrorCode()).isEqualTo(SystemErrorCodes.USER_DELETE_TOKEN_ACTIVE));
        }
        assertThat(userService.getUser(id)).isPresent();
        assertThat(authService.authenticate(committed.get().token())).isPresent();
        authService.logout(committed.get().token());
        userService.deleteUser(id);
        assertThat(userService.getUser(id)).isEmpty();
    }

    @Test
    void bcryptRejectsSuffixAfterTheUtf8LimitAndAcceptsLegacyShortPassword() {
        String max = "密".repeat(24);
        long id = createUser("bcrypt-limit", max);
        assertThat(authService.login(new LoginCommand("bcrypt-limit", max, "ip", "ua")).userInfo().id()).isEqualTo(id);
        assertThatThrownBy(() -> authService.login(new LoginCommand("bcrypt-limit", max + "a", "ip", "ua")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("72 字节");
        assertThat(activeSessionCount(id)).isEqualTo(1);
        long legacy = createUser("legacy-short-password", "secret1");
        jdbcTemplate.update("UPDATE sys_user SET password=? WHERE id=?", passwordEncoder.encode("x"), legacy);
        assertThat(authService.login(new LoginCommand("legacy-short-password", "x", "ip", "ua")).userInfo().id())
                .isEqualTo(legacy);
    }

    @Test
    void sessionAndLoginLogStoreBoundedUnicodeUserAgent() {
        long id = createUser("unicode-agent", "secret1");
        String header = "😀".repeat(600);
        String bounded = "😀".repeat(512);
        authService.login(new LoginCommand("unicode-agent", "secret1", "ip", header));
        assertThatThrownBy(() -> authService.login(new LoginCommand("unicode-agent", "wrong", "ip", header)))
                .isInstanceOf(BusinessException.class);
        assertThat(jdbcTemplate.queryForObject("SELECT user_agent FROM sys_user_token WHERE user_id=?",
                String.class, id)).isEqualTo(bounded);
        assertThat(jdbcTemplate.queryForList("SELECT user_agent FROM sys_login_log WHERE username=?",
                String.class, "unicode-agent")).containsExactly(bounded, bounded);
    }

    private int activeSessionCount(long userId) {
        return jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM sys_user_token
                WHERE user_id=? AND deleted_millis=0 AND expire_time>UTC_TIMESTAMP(3)
                """, Integer.class, userId);
    }

    @Test
    void httpWriteRecordsRealAuditOperatorFromCurrentUser() {
        SecurityContextHolder.getContext().setAuthentication(
                new TokenAuthentication(new LoginUser(4242L, null, Set.of(), Set.of("BOSS"), false)));
        long deptId = deptService.createDept(new DeptCreateCommand("审计部", 100L, null, null, 0));
        Long creator = jdbcTemplate.queryForObject("SELECT creator FROM sys_dept WHERE id = ?", Long.class, deptId);
        assertThat(creator).isEqualTo(4242L);
    }

    @Test
    void concurrentLoginAndDisableNeverLeaveAValidSessionForDisabledUser() throws Exception {
        long id = createUser("heidi", "secret1");
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        var loginResult = new java.util.concurrent.atomic.AtomicReference<LoginResult>();
        var done = new CountDownLatch(2);
        pool.execute(() -> {
            try {
                start.await();
                loginResult.set(authService.login(new LoginCommand("heidi", "secret1", "ip", "ua")));
            } catch (Exception ignored) {
                // 登录被禁用竞争拒绝属可接受结果。
            } finally {
                done.countDown();
            }
        });
        pool.execute(() -> {
            try {
                start.await();
                userService.updateUserStatus(id, 1);
            } catch (Exception ignored) {
                // 竞争下任一侧失败都可接受，关键是最终不残留有效会话。
            } finally {
                done.countDown();
            }
        });
        start.countDown();
        assertThat(done.await(15, TimeUnit.SECONDS)).isTrue();
        pool.shutdownNow();

        // 用户已禁用：任何已签发的 Token 在后续认证都必须失效。
        if (loginResult.get() != null) {
            assertThat(authService.authenticate(loginResult.get().token())).isEmpty();
        }
        assertThat(onlineStatusApi.isOnline(id)).isFalse();
    }

    @Test
    void bossBoundUserLoadsAllSeededSystemPermissions() {
        long id = createUser("boss-user", "secret1");
        rolePermission.bindRoleByCode(id, "BOSS", 0L, Instant.now());
        var effective = rolePermission.loadEffective(id);
        assertThat(effective.roleCodes()).containsExactly("BOSS");
        assertThat(effective.permissions()).contains(
                "system:user:query", "system:user:create", "system:dept:query", "system:dept:delete");
    }

    @Test
    void disabledAncestorMenuInvalidatesDescendantPermissionsOnNextLoad() {
        long id = createUser("menu-user", "secret1");
        rolePermission.bindRoleByCode(id, "BOSS", 0L, Instant.now());
        assertThat(rolePermission.loadEffective(id).permissions()).contains("system:user:create");

        // 禁用“用户管理”目录/菜单（id=2）：其查询与按钮权限在下次加载全部失效。
        jdbcTemplate.update("UPDATE sys_menu SET status = 1 WHERE id = 2");
        var after = rolePermission.loadEffective(id).permissions();
        assertThat(after).doesNotContain("system:user:query", "system:user:create", "system:user:delete");
        // 部门分支不受影响。
        assertThat(after).contains("system:dept:query");
    }

    @Test
    void logicallyDeletedRoleMenuStopsGrantingPermission() {
        long id = createUser("grant-user", "secret1");
        rolePermission.bindRoleByCode(id, "BOSS", 0L, Instant.now());
        assertThat(rolePermission.loadEffective(id).permissions()).contains("system:dept:delete");
        // 逻辑删除 BOSS→部门删除按钮 的授权（menu id=10）。
        jdbcTemplate.update("UPDATE sys_role_menu SET deleted_millis = ? WHERE role_id = 1 AND menu_id = 10",
                Instant.now().toEpochMilli());
        assertThat(rolePermission.loadEffective(id).permissions()).doesNotContain("system:dept:delete");
    }

    @Test
    void roleApiReflectsEnabledRolesAndValidatesExistence() {
        long id = createUser("roleapi-user", "secret1");
        rolePermission.bindRoleByCode(id, "BOSS", 0L, Instant.now());
        assertThat(roleApi.getRoleCodesByUserId(id)).containsExactly("BOSS");

        Long bossId = jdbcTemplate.queryForObject("SELECT id FROM sys_role WHERE code = 'BOSS'", Long.class);
        roleApi.validateRolesExist(List.of(bossId));
        assertThatThrownBy(() -> roleApi.validateRolesExist(List.of(999999L)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void authorizationChangeTakesEffectOnNextLoad() {
        long id = createUser("change-user", "secret1");
        assertThat(rolePermission.loadEffective(id).permissions()).isEmpty();
        rolePermission.bindRoleByCode(id, "BOSS", 0L, Instant.now());
        assertThat(rolePermission.loadEffective(id).permissions()).contains("system:dept:query");
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class PaginationConfiguration {
        @Bean
        MybatisPlusInterceptor mybatisPlusInterceptor() {
            var interceptor = new MybatisPlusInterceptor();
            interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
            return interceptor;
        }
    }
}
