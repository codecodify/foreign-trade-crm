package com.codecodify.crm.core.modules.system.user.support;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.api.user.OnlineStatusApi;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.WorkTimeRangeDto;
import com.codecodify.crm.core.modules.system.dept.application.DeptApplicationService;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptCreateCommand;
import com.codecodify.crm.core.modules.system.user.application.UserApplicationService;
import com.codecodify.crm.core.modules.system.user.application.dto.CreatedUser;
import com.codecodify.crm.core.modules.system.user.application.dto.FieldChange;
import com.codecodify.crm.core.modules.system.user.application.dto.UserPageQuery;
import com.codecodify.crm.core.modules.system.user.application.dto.UserUpdateCommand;
import com.codecodify.crm.core.modules.system.user.infrastructure.persistence.UserMapper;
import com.codecodify.crm.core.modules.system.user.infrastructure.persistence.UserPersistenceAdapter;
import com.codecodify.crm.core.modules.system.dept.infrastructure.persistence.DeptPersistenceAdapter;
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
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.flywaydb.core.Flyway;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import javax.sql.DataSource;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import java.net.URI;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 真实 MySQL 8.0 集成验证：V2 迁移、BCrypt 哈希与审计、账号唯一与删除重建、
 * 部门挂靠校验、资料三态与工作时间成对、禁用事务、改密旧哈希校验、
 * 部门/用户相互引用保护及工作时间时区。会话吊销与 401/403 依赖 01，未在本类验证。
 * 复用 DeptItApplication 作为 System 测试宿主（显式 classes 选择）。
 */
@SpringBootTest(classes = {DeptItApplication.class, UserIT.PaginationConfiguration.class},
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.datasource.url=${crm.user-it.url}")
@ActiveProfiles("mysql-it")
@ContextConfiguration(initializers = UserItDatabaseInitializer.class)
class UserIT {

    /** 改密自助操作在认证落地前使用固定测试身份。 */
    private static final long SELF_ID = 1L;

    @Autowired UserApplicationService userService;
    @Autowired DeptApplicationService deptService;
    @Autowired UserApi userApi;
    @Autowired OnlineStatusApi onlineStatusApi;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired UserTestDatabase ownedDatabase;
    @Autowired DataSource dataSource;
    @Autowired UserMapper userMapper;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired Environment environment;
    @MockitoSpyBean UserPersistenceAdapter userStore;
    @MockitoSpyBean DeptPersistenceAdapter deptStore;
    /** 认证落地前审计身份默认系统 0；改密自助场景按需指向固定测试用户。 */
    @MockitoBean com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver operatorResolver;

    /** system 测试不依赖 Composition；分页插件在本测试上下文内按同一规则注册。 */
    @TestConfiguration(proxyBeanMethods = false)
    static class PaginationConfiguration {
        @Bean
        MybatisPlusInterceptor mybatisPlusInterceptor() {
            var interceptor = new MybatisPlusInterceptor();
            interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
            return interceptor;
        }
    }

    @AfterEach
    void cleanup() throws Exception {
        ownedDatabase.cleanup(dataSource);
    }

    private CreatedUser create(String username) {
        return userService.createUser(new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                username, null, "员工-" + username, null, null, null, null, null, null, null, null));
    }

    private long createDept(String name, int status) {
        return deptService.createDept(new DeptCreateCommand(name, 100L, null, null, status));
    }

    @Test
    void migrationCreatesUniqueUsernameIndexIncludingDeleteFlag() {
        Integer columns = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM information_schema.statistics
                WHERE table_schema = DATABASE() AND table_name = 'sys_user'
                  AND index_name = 'uk_sys_user_username'
                """, Integer.class);
        assertThat(columns).isEqualTo(2);
    }

    @Test
    void createUserStoresBcryptHashRandomPasswordAndAudit() {
        CreatedUser created = create("alice");
        assertThat(created.initialPassword()).hasSize(12);

        var row = jdbcTemplate.queryForMap("SELECT password, creator, updater, status, deleted_millis FROM sys_user WHERE id = ?",
                created.id());
        String hash = (String) row.get("password");
        // BCrypt 哈希不落明文，长度约 60 字符。
        assertThat(hash).startsWith("$2").hasSizeGreaterThanOrEqualTo(59);
        assertThat(passwordEncoder.matches(created.initialPassword(), hash)).isTrue();
        assertThat(passwordEncoder.matches("secret1", hash)).isFalse();
        // 操作者尚未接入认证，按约定为 0（系统），不伪造管理员。
        assertThat(row.get("creator")).isEqualTo(0L);
        assertThat(row.get("status")).isEqualTo(0);
        assertThat(row.get("deleted_millis")).isEqualTo(0L);
    }

    @Test
    void usernameIsUniqueUntilLogicallyDeleted() {
        CreatedUser first = create("bob");
        assertThatThrownBy(() -> create("bob"))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_USERNAME_EXISTS));

        // 删除后 deleted_millis 变为非 0，同名账号可复用。
        userService.deleteUser(first.id());
        Long deletedMillis = jdbcTemplate.queryForObject(
                "SELECT deleted_millis FROM sys_user WHERE id = ?", Long.class, first.id());
        assertThat(deletedMillis).isPositive();
        assertThat(create("bob").initialPassword()).isNotBlank();
    }

    @Test
    void createUserValidatesDeptExistsAndEnabled() {
        long enabled = createDept("启用部", 0);
        long disabled = createDept("停用部", 1);

        assertThat(create("carol").id()).isPositive();
        assertThat(userService.createUser(new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                "dave", "secret1", "戴夫", enabled, null, null, null, null, null, null, null)).id()).isPositive();

        assertThatThrownBy(() -> userService.createUser(new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                "erin", "secret1", "艾琳", disabled, null, null, null, null, null, null, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_DEPT_DISABLED));
        assertThatThrownBy(() -> userService.createUser(new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                "frank", "secret1", "弗兰克", 999999L, null, null, null, null, null, null, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_DEPT_NOT_FOUND));
    }

    @Test
    void updateUserAppliesThreeStatesAndWorkTimePair() {
        long dept = createDept("销售部", 0);
        long id = userService.createUser(new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                "grace", "secret1", "格蕾丝", dept, "g@b.com", "13800001111", null, null, null, null, null)).id();

        userService.updateUser(new UserUpdateCommand(id, FieldChange.of("新名字"), FieldChange.of(null),
                FieldChange.of(null), FieldChange.absent(),
                FieldChange.of(LocalTime.of(8, 30)), FieldChange.of(LocalTime.of(17, 30)), FieldChange.absent()));

        var row = jdbcTemplate.queryForMap(
                "SELECT nickname, dept_id, email, work_start_time, work_end_time FROM sys_user WHERE id = ?", id);
        assertThat(row.get("nickname")).isEqualTo("新名字");
        assertThat(row.get("dept_id")).isNull();
        assertThat(row.get("email")).isNull();
        assertThat(row.get("work_start_time")).isEqualTo(java.sql.Time.valueOf(LocalTime.of(8, 30)));
        assertThat(row.get("work_end_time")).isEqualTo(java.sql.Time.valueOf(LocalTime.of(17, 30)));

        // 显式 null 成对提供：清空覆盖，回到跟随全局。
        userService.updateUser(new UserUpdateCommand(id, FieldChange.absent(), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent(), FieldChange.of(null), FieldChange.of(null),
                FieldChange.absent()));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT work_start_time FROM sys_user WHERE id = ?", Object.class, id)).isNull();

        // 只提供一半被命令契约拒绝，未触达存储。
        assertThatThrownBy(() -> userService.updateUser(new UserUpdateCommand(id, FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent(), FieldChange.absent(),
                FieldChange.of(LocalTime.of(9, 0)), FieldChange.absent(), FieldChange.absent())))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void disabledUsersStayQueryableButFailEnabledValidation() {
        long id = create("heidi").id();
        userService.updateUserStatus(id, 1);
        userApi.disableUser(id);

        assertThat(userApi.getUser(id)).isPresent();
        assertThat(userApi.getUsers(List.of(id))).hasSize(1);
        assertThatThrownBy(() -> userApi.validateUsersExist(List.of(id)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_NOT_FOUND));

        // 状态列与更新审计一并写入。
        var row = jdbcTemplate.queryForMap("SELECT status, updater FROM sys_user WHERE id = ?", id);
        assertThat(row.get("status")).isEqualTo(1);
        assertThat(row.get("updater")).isEqualTo(0L);
    }

    @Test
    void updateOwnPasswordChecksOldHashAndClearsFlag() {
        // 固定身份用户：待改密标志为真，旧密码哈希可校验。
        jdbcTemplate.update("""
                INSERT INTO sys_user (id, username, password, nickname, password_change_required, creator, updater)
                VALUES (?, 'self', ?, '本人', 1, 0, 0)
                """, SELF_ID, passwordEncoder.encode("old-secret"));
        org.mockito.Mockito.when(operatorResolver.resolve()).thenReturn(SELF_ID);

        assertThatThrownBy(() -> userService.updateOwnPassword("wrong", "new-secret"))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_OLD_PASSWORD_MISMATCH));

        userService.updateOwnPassword("old-secret", "new-secret");
        var row = jdbcTemplate.queryForMap(
                "SELECT password, password_change_required, updater FROM sys_user WHERE id = ?", SELF_ID);
        assertThat(passwordEncoder.matches("new-secret", (String) row.get("password"))).isTrue();
        assertThat(row.get("password_change_required")).isEqualTo(false);
        assertThat(row.get("updater")).isEqualTo(SELF_ID);
    }

    @Test
    void deleteUserIsBlockedWhileReferencedAsDeptLeader() {
        long leader = create("leader").id();
        long dept = createDept("负责人部门", 0);
        deptService.updateDept(new com.codecodify.crm.core.modules.system.dept.application.dto.DeptUpdateCommand(
                dept, com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.absent(),
                com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.absent(),
                com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.of(leader),
                com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.absent(),
                com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.absent()));

        assertThatThrownBy(() -> userService.deleteUser(leader))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_REFERENCED_AS_DEPT_LEADER));

        // 清空负责人后删除成功。
        deptService.updateDept(new com.codecodify.crm.core.modules.system.dept.application.dto.DeptUpdateCommand(
                dept, com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.absent(),
                com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.absent(),
                com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.of(null),
                com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.absent(),
                com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.absent()));
        userService.deleteUser(leader);
        assertThat(userApi.getUser(leader)).isEmpty();
    }

    @Test
    void deptLeaderValidationRequiresExistingEnabledUser() {
        long disabledUser = create("ivan").id();
        userService.updateUserStatus(disabledUser, 1);

        assertThatThrownBy(() -> deptService.createDept(new DeptCreateCommand("无主部", 100L, 999999L, null, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_NOT_FOUND));
        assertThatThrownBy(() -> deptService.createDept(new DeptCreateCommand("停用负责人部", 100L, disabledUser, null, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_DISABLED));

        long enabledUser = create("judith").id();
        assertThat(deptService.createDept(new DeptCreateCommand("有效负责人部", 100L, enabledUser, null, null)))
                .isPositive();
    }

    @Test
    void deptDeletionIsBlockedOnlyByEnabledUsers() {
        long dept = createDept("占用部门", 0);
        long enabled = userService.createUser(new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                "kate", "secret1", "凯特", dept, null, null, null, null, null, null, null)).id();

        assertThatThrownBy(() -> deptService.deleteDept(dept))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_DEPT_HAS_ENABLED_USERS));

        // 禁用用户不阻塞部门删除；历史归属按原约定保留。
        userService.updateUserStatus(enabled, 1);
        deptService.deleteDept(dept);
        assertThat(userApi.getUser(enabled)).isPresent();
        assertThat(userApi.getUsersByDeptIds(List.of(dept)).getFirst().id()).isEqualTo(enabled);
    }

    @Test
    void pageQueryAndSimpleListFollowFilters() {
        long dept = createDept("分页部门", 0);
        userService.createUser(new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                "page-a", "secret1", "分页甲", dept, null, null, null, null, null, null, null));
        long disabled = userService.createUser(new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                "page-b", "secret1", "分页乙", dept, null, null, null, null, null, null, null)).id();
        create("page-c");

        var byDept = userService.getUserPage(new UserPageQuery(1, 10, dept, null, null));
        assertThat(byDept.total()).isEqualTo(2);
        var byKeyword = userService.getUserPage(new UserPageQuery(1, 10, null, null, "分页甲"));
        assertThat(byKeyword.total()).isEqualTo(1);
        assertThat(byKeyword.items().getFirst().username()).isEqualTo("page-a");

        userService.updateUserStatus(disabled, 1);
        var simpleList = userService.getSimpleUsers();
        assertThat(simpleList).extracting(com.codecodify.crm.core.modules.system.user.application.dto.UserSimpleView::id)
                .doesNotContain(disabled);
        var enabledOnly = userService.getUserPage(new UserPageQuery(1, 10, null, 0, null));
        assertThat(enabledOnly.items()).allSatisfy(user -> assertThat(user.status()).isZero());
    }

    @Test
    void workTimeHonorsZoneOverridesAndTokenFreeOffline() {
        long follower = create("follow").id();
        long overridden = userService.createUser(new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                "early", "secret1", "早班", null, null, null, LocalTime.of(8, 0), LocalTime.of(16, 0),
                null, null, null)).id();

        WorkTimeRangeDto global = onlineStatusApi.getWorkTimeRange(follower, LocalDate.of(2026, 10, 26));
        assertThat(global.start()).isEqualTo(LocalTime.of(9, 0));
        assertThat(global.end()).isEqualTo(LocalTime.of(18, 0));
        assertThat(global.zoneId()).isEqualTo(java.time.ZoneId.of("Asia/Shanghai"));
        assertThat(global.overridden()).isFalse();

        WorkTimeRangeDto personal = onlineStatusApi.getWorkTimeRange(overridden, LocalDate.of(2026, 10, 26));
        assertThat(personal.start()).isEqualTo(LocalTime.of(8, 0));
        assertThat(personal.overridden()).isTrue();

        // 2026-10-26 为周一：09:30 上海时间在班内，08:30 在全局班外但在个人班内。
        Instant mondayMorning = Instant.parse("2026-10-26T01:30:00Z");
        assertThat(onlineStatusApi.isInWorkTime(follower, mondayMorning)).isTrue();
        assertThat(onlineStatusApi.isInWorkTime(overridden, Instant.parse("2026-10-26T00:30:00Z"))).isTrue();
        assertThat(onlineStatusApi.isInWorkTime(follower, Instant.parse("2026-10-26T00:30:00Z"))).isFalse();
        // 2026-10-31 为周六：任何时刻都不在工作时间内。
        assertThat(onlineStatusApi.isInWorkTime(follower, Instant.parse("2026-10-31T02:00:00Z"))).isFalse();

        // 认证子域未落地（无 UserTokenPort 实现）：无人持有会话，全部离线。
        assertThat(onlineStatusApi.isOnline(follower)).isFalse();
        assertThat(onlineStatusApi.getOnlineUserIds(List.of(follower, overridden))).isEmpty();
    }

    @Test
    void wholeSecondWorkTimesRoundTripAndFractionalInputsNeverDamageTheUser() {
        long id = userService.createUser(new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                "second-precision", "secret1", "整秒班次", null, null, null,
                LocalTime.of(9, 0, 1), LocalTime.of(9, 0, 2), null, null, null)).id();
        assertThat(userService.getUser(id).orElseThrow().workStartTime()).isEqualTo(LocalTime.of(9, 0, 1));
        assertThat(userService.getUser(id).orElseThrow().workEndTime()).isEqualTo(LocalTime.of(9, 0, 2));
        assertThatThrownBy(() -> userService.createUser(
                new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                        "fraction-create", "secret1", "拒绝小数秒", null, null, null,
                        LocalTime.parse("09:00:00.100"), LocalTime.parse("09:00:00.200"), null, null, null)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> userService.updateUser(timeUpdate(id,
                LocalTime.parse("09:00:00.100"), LocalTime.parse("09:00:00.200"))))
                .isInstanceOf(BusinessException.class);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_user", Long.class)).isEqualTo(1L);
        assertThat(userService.getUser(id).orElseThrow().workStartTime()).isEqualTo(LocalTime.of(9, 0, 1));
        assertThat(userService.updateUser(timeUpdate(id, LocalTime.of(10, 0, 3), LocalTime.of(10, 0, 4)))).isTrue();
        assertThat(userService.getUser(id).orElseThrow().workEndTime()).isEqualTo(LocalTime.of(10, 0, 4));
        assertThat(userService.updateUserStatus(id, 1)).isTrue();
        userService.deleteUser(id);
        assertThat(userService.getUser(id)).isEmpty();
    }

    @Test
    void profileValidationProtectsDirectJavaCallsAndPreservesStoredFieldsOnFailure() {
        long id = userService.createUser(new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                "profile-validation", "secret1", "资料校验", null, "valid@example.com", "123", null, null,
                null, null, "旧备注")).id();
        for (String[] fields : new String[][]{{"not-an-email", null, null},
                {"a".repeat(64) + "@" + "b".repeat(60) + ".com", null, null},
                {null, "1".repeat(33), null}, {null, null, "备".repeat(501)}}) {
            assertThatThrownBy(() -> userService.createUser(
                    new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                            "invalid-profile", null, "拒绝资料", null, fields[0], fields[1], null, null,
                            null, null, fields[2])))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> userService.updateUser(new UserUpdateCommand(id, FieldChange.absent(),
                    FieldChange.absent(), FieldChange.of(fields[0]), FieldChange.of(fields[1]),
                    FieldChange.absent(), FieldChange.absent(), FieldChange.of(fields[2]))))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_user", Long.class)).isEqualTo(1L);
        var user = userService.getUser(id).orElseThrow();
        assertThat(user.email()).isEqualTo("valid@example.com");
        assertThat(user.mobile()).isEqualTo("123");
        assertThat(user.remark()).isEqualTo("旧备注");
    }

    @Test
    void leaderReferenceIndexMatchesTheCurrentReadAndAllowsUnrelatedDepartmentWrites() throws Exception {
        long user = create("unreferenced-user").id();
        long unrelated = createDept("无关部门", 0);
        assertThat(jdbcTemplate.queryForList("""
                SELECT COLUMN_NAME FROM information_schema.statistics
                WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='sys_dept'
                  AND INDEX_NAME='idx_sys_dept_leader_active' ORDER BY SEQ_IN_INDEX
                """, String.class)).containsExactly("leader_user_id", "deleted_millis", "id");
        assertThat(jdbcTemplate.queryForMap("""
                EXPLAIN SELECT id FROM sys_dept WHERE leader_user_id=? AND deleted_millis=0
                ORDER BY id LIMIT 1 FOR UPDATE
                """, user).get("key")).isEqualTo("idx_sys_dept_leader_active");
        try (var executor = Executors.newSingleThreadExecutor()) {
            new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                assertThat(userMapper.selectLeaderDeptIdForUpdate(user)).isNull();
                Future<Integer> update = executor.submit(() -> {
                    try (var connection = dataSource.getConnection(); var statement = connection.createStatement()) {
                        connection.setAutoCommit(false);
                        int timeout;
                        try (var rows = statement.executeQuery("SELECT @@session.innodb_lock_wait_timeout")) {
                            rows.next(); timeout = rows.getInt(1);
                        }
                        try {
                            statement.execute("SET SESSION innodb_lock_wait_timeout=1");
                            return statement.executeUpdate("UPDATE sys_dept SET sort=sort+1 WHERE id=" + unrelated);
                        } finally {
                            connection.rollback();
                            statement.execute("SET SESSION innodb_lock_wait_timeout=" + timeout);
                        }
                    }
                });
                assertThat(await(update)).isEqualTo(1);
            });
        }
        assertThat(deptService.getDept(unrelated).orElseThrow().sort()).isZero();
    }

    @Test
    void deleteSeesCommittedLeaderReferencesEvenInsideAnOlderRepeatableReadSnapshot() {
        long leader = create("rr-leader").id();
        long dept = createDept("负责人当前读", 0);
        var tx = new TransactionTemplate(transactionManager);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        try (var executor = Executors.newSingleThreadExecutor()) {
            assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
                assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM sys_dept WHERE leader_user_id=? AND deleted_millis=0", Long.class, leader))
                        .isZero();
                await(executor.submit(() -> assignLeader(dept, leader)));
                userService.deleteUser(leader);
            })).isInstanceOfSatisfying(BusinessException.class,
                    ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_REFERENCED_AS_DEPT_LEADER));
        }
        assertThat(userApi.getUser(leader)).isPresent();
        assertThat(deptService.getDept(dept).orElseThrow().leaderUserId()).isEqualTo(leader);
    }

    @Test
    void deletedLeaderCannotBeAssignedEvenInsideAnOlderRepeatableReadSnapshot() {
        long leader = create("deleted-leader").id();
        long dept = createDept("删除后引用拒绝", 0);
        var tx = new TransactionTemplate(transactionManager);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        try (var executor = Executors.newSingleThreadExecutor()) {
            assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
                assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM sys_user WHERE id=? AND deleted_millis=0", Long.class, leader)).isEqualTo(1L);
                await(executor.submit(() -> {userService.deleteUser(leader); return true;}));
                assignLeader(dept, leader);
            })).isInstanceOfSatisfying(BusinessException.class,
                    ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_NOT_FOUND));
        }
        assertThat(deptService.getDept(dept).orElseThrow().leaderUserId()).isNull();
    }

    @Test
    void departmentDeletionSeesEnabledUsersCommittedAfterItsOldSnapshot() {
        long dept = createDept("用户挂靠当前读", 0);
        var tx = new TransactionTemplate(transactionManager);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        try (var executor = Executors.newSingleThreadExecutor()) {
            assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
                assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM sys_user WHERE dept_id=? AND deleted_millis=0", Long.class, dept)).isZero();
                await(executor.submit(() -> userService.createUser(
                        new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                                "attached-after-snapshot", "secret1", "并发挂靠", dept, null, null, null, null,
                                null, null, null))));
                deptService.deleteDept(dept);
            })).isInstanceOfSatisfying(BusinessException.class,
                    ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_DEPT_HAS_ENABLED_USERS));
        }
        assertThat(deptService.getDept(dept)).isPresent();
    }

    @Test
    void assignmentRejectsDepartmentsDisabledOrDeletedAfterAnOldSnapshot() {
        long user = create("assignment-target").id();
        try (var executor = Executors.newSingleThreadExecutor()) {
            for (boolean delete : new boolean[]{true, false}) {
                for (boolean create : new boolean[]{true, false}) {
                    long dept = createDept(delete ? "并发删除部门" : "并发禁用部门", 0);
                    var tx = new TransactionTemplate(transactionManager);
                    tx.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
                    assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
                        assertThat(jdbcTemplate.queryForObject(
                                "SELECT status FROM sys_dept WHERE id=? AND deleted_millis=0", Integer.class, dept)).isZero();
                        await(executor.submit(() -> {
                            if (delete) {
                                deptService.deleteDept(dept);
                            } else {
                                deptService.updateDept(new com.codecodify.crm.core.modules.system.dept.application.dto.DeptUpdateCommand(
                                        dept, com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.absent(),
                                        com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.absent(),
                                        com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.absent(),
                                        com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.absent(),
                                        com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.of(1)));
                            }
                            return true;
                        }));
                        if (create) {
                            userService.createUser(new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                                    "rejected-assignment", "secret1", "拒绝挂靠", dept, null, null, null, null,
                                    null, null, null));
                        } else {
                            userService.updateUser(new UserUpdateCommand(user, FieldChange.absent(), FieldChange.of(dept),
                                    FieldChange.absent(), FieldChange.absent(), FieldChange.absent(), FieldChange.absent(),
                                    FieldChange.absent()));
                        }
                    })).isInstanceOfSatisfying(BusinessException.class,
                            ex -> assertThat(ex.getErrorCode()).isEqualTo(delete
                                    ? SystemErrorCodes.USER_DEPT_NOT_FOUND : SystemErrorCodes.USER_DEPT_DISABLED));
                }
            }
        }
        assertThat(userService.getUser(user).orElseThrow().deptId()).isNull();
    }

    @Test
    void v3UpgradesExistingV2WithoutChangingBusinessDataOrHistoricalChecksums() throws Exception {
        var settings = UserTestDatabase.Settings.from(environment);
        URI uri = URI.create(settings.url().substring("jdbc:".length()));
        String schema = "crm_user_it_upgrade_" + UUID.randomUUID().toString().replace("-", "");
        String url = "jdbc:mysql://" + uri.getRawAuthority() + "/" + schema
                + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
        String serverId = jdbcTemplate.queryForObject("SELECT @@server_uuid", String.class);
        jdbcTemplate.execute("CREATE DATABASE `" + schema + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        try {
            Flyway.configure().dataSource(url, settings.username(), settings.password())
                    .locations("classpath:db/migration/system").target("2").load().migrate();
            jdbcTemplate.update("INSERT INTO `" + schema + "`.sys_user (id,username,password,nickname) VALUES (1,'upgrade','hash','升级哨兵')");
            jdbcTemplate.update("UPDATE `" + schema + "`.sys_dept SET leader_user_id=1 WHERE id=100");
            var before = jdbcTemplate.queryForList("SELECT version, checksum FROM `" + schema
                    + "`.flyway_schema_history WHERE version IN ('1','2') ORDER BY installed_rank");
            Flyway.configure().dataSource(url, settings.username(), settings.password())
                    .locations("classpath:db/migration/system").load().migrate();
            assertThat(jdbcTemplate.queryForList("SELECT version, checksum FROM `" + schema
                    + "`.flyway_schema_history WHERE version IN ('1','2') ORDER BY installed_rank")).isEqualTo(before);
            assertThat(jdbcTemplate.queryForObject("SELECT nickname FROM `" + schema + "`.sys_user WHERE id=1", String.class))
                    .isEqualTo("升级哨兵");
            assertThat(jdbcTemplate.queryForObject("SELECT leader_user_id FROM `" + schema + "`.sys_dept WHERE id=100", Long.class))
                    .isEqualTo(1L);
            assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM information_schema.statistics WHERE TABLE_SCHEMA=?"
                    + " AND TABLE_NAME='sys_dept' AND INDEX_NAME='idx_sys_dept_leader_active'", Integer.class, schema)).isEqualTo(3);
        } finally {
            assertThat(jdbcTemplate.queryForObject("SELECT @@server_uuid", String.class)).isEqualTo(serverId);
            jdbcTemplate.execute("DROP DATABASE `" + schema + "`");
        }
    }

    private static UserUpdateCommand timeUpdate(long id, LocalTime start, LocalTime end) {
        return new UserUpdateCommand(id, FieldChange.absent(), FieldChange.absent(), FieldChange.absent(),
                FieldChange.absent(), FieldChange.of(start), FieldChange.of(end), FieldChange.absent());
    }

    @Test
    void leaderUpdateAndUserDeletionRecoverFromRealDeadlocks() throws Exception {
        var race = new UserReferenceRace(userService, deptService, userStore, deptStore, jdbcTemplate, transactionManager);
        for (int round = 0; round < 3; round++) { race.verify("update-race-" + round, false, false); }
    }

    @Test
    void leaderCreationAndUserDeletionRecoverFromRealDeadlocks() throws Exception {
        var race = new UserReferenceRace(userService, deptService, userStore, deptStore, jdbcTemplate, transactionManager);
        for (int round = 0; round < 3; round++) { race.verify("create-race-" + round, true, false); }
    }

    @Test
    void outerTransactionDeadlocksReturnConflictAndRollbackAllParentWrites() throws Exception {
        var race = new UserReferenceRace(userService, deptService, userStore, deptStore, jdbcTemplate, transactionManager);
        for (int round = 0; round < 3; round++) { race.verify("outer-race-" + round, false, true); }
    }

    @Test
    void javaPasswordPolicyRejectsShortInputsAndSupportsUtf8LimitsAndLegacyOldPasswords() {
        long id = userService.createUser(new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                "password-boundary", "old-secret", "密码边界", null, null, null, null, null, null, null, null)).id();
        org.mockito.Mockito.when(operatorResolver.resolve()).thenReturn(id);
        String initialHash = jdbcTemplate.queryForObject("SELECT password FROM sys_user WHERE id=?", String.class, id);
        for (String invalid : new String[]{"x", "12345", "      ", "x".repeat(73), "密".repeat(25)}) {
            assertThatThrownBy(() -> userService.createUser(new com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand(
                    "invalid-password", invalid, "拒绝密码", null, null, null, null, null, null, null, null)))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> userService.updateOwnPassword("old-secret", invalid)).isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(jdbcTemplate.queryForObject("SELECT password FROM sys_user WHERE id=?", String.class, id)).isEqualTo(initialHash);
        String old = "old-secret";
        for (String valid : new String[]{"123456", "x".repeat(72), "密".repeat(24)}) {
            userService.updateOwnPassword(old, valid);
            assertThat(passwordEncoder.matches(valid, jdbcTemplate.queryForObject("SELECT password FROM sys_user WHERE id=?", String.class, id)))
                    .isTrue();
            old = valid;
        }
        jdbcTemplate.update("UPDATE sys_user SET password=?, password_change_required=1 WHERE id=?", passwordEncoder.encode("x"), id);
        userService.updateOwnPassword("x", "new-secret");
        assertThat(passwordEncoder.matches("new-secret", jdbcTemplate.queryForObject("SELECT password FROM sys_user WHERE id=?", String.class, id))).isTrue();
    }

    @Test
    void v4ArchivesAndRepairsLegacyWorkTimesWithoutChangingValidOrDeletedRows() {
        var settings = UserTestDatabase.Settings.from(environment);
        URI uri = URI.create(settings.url().substring("jdbc:".length()));
        String serverId = jdbcTemplate.queryForObject("SELECT @@server_uuid", String.class);
        for (String target : new String[]{"2", "3"}) {
            String schema = "crm_user_it_repair_" + UUID.randomUUID().toString().replace("-", "");
            String url = "jdbc:mysql://" + uri.getRawAuthority() + "/" + schema
                    + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
            jdbcTemplate.execute("CREATE DATABASE `" + schema + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            try {
                var source = new DriverManagerDataSource(url, settings.username(), settings.password());
                var fixture = new JdbcTemplate(source);
                Flyway.configure().dataSource(source).locations("classpath:db/migration/system").target(target).load().migrate();
                String hash = passwordEncoder.encode("old-secret");
                String[][] times = {{"09:00:00", "09:00:00"}, {"18:00:00", "09:00:00"},
                        {"09:00:00", null}, {null, "18:00:00"}, {"-01:00:00", "18:00:00"},
                        {"09:00:00", "25:00:00"}, {"09:00:01", "18:00:02"}, {null, null},
                        {"09:00:00", "09:00:00"}};
                int base = Integer.parseInt(target) * 1000;
                for (int i = 0; i < times.length; i++) {
                    fixture.update("""
                            INSERT INTO sys_user (id,username,password,nickname,email,mobile,remark,
                              work_start_time,work_end_time,password_change_required,status,
                              creator,create_time,updater,update_time,deleted_millis)
                            VALUES (?,?,?,?, 'legacy@example.com','123','original',?,?,1,?,
                              17,'2019-01-01 00:00:00.000',42,'2020-01-02 03:04:05.678',?)
                            """, base + i, "repair-" + base + "-" + i, hash, "升级哨兵", times[i][0], times[i][1],
                            i == 1 ? 1 : 0, i == 8 ? 123L : 0L);
                }
                var stableFields = fixture.queryForList("""
                        SELECT id,username,password,nickname,email,mobile,remark,password_change_required,status,
                          creator,DATE_FORMAT(create_time,'%Y-%m-%d %H:%i:%s.%f') created,deleted_millis
                        FROM sys_user ORDER BY id
                        """);
                var unchangedRows = fixture.queryForList("SELECT * FROM sys_user WHERE id>=? ORDER BY id", base + 6);
                var history = fixture.queryForList("SELECT version,checksum FROM flyway_schema_history WHERE version<=? ORDER BY installed_rank", target);
                Flyway.configure().dataSource(source).locations("classpath:db/migration/system").load().migrate();
                assertThat(fixture.queryForList("""
                        SELECT id,username,password,nickname,email,mobile,remark,password_change_required,status,
                          creator,DATE_FORMAT(create_time,'%Y-%m-%d %H:%i:%s.%f') created,deleted_millis
                        FROM sys_user ORDER BY id
                        """)).isEqualTo(stableFields);
                assertThat(fixture.queryForList("SELECT * FROM sys_user WHERE id>=? ORDER BY id", base + 6)).isEqualTo(unchangedRows);
                assertThat(fixture.queryForList("SELECT version,checksum FROM flyway_schema_history WHERE version<=? ORDER BY installed_rank", target))
                        .isEqualTo(history);
                assertThat(fixture.queryForObject("SELECT COUNT(*) FROM sys_user_work_time_repair", Integer.class)).isEqualTo(6);
                assertThat(fixture.queryForObject("""
                        SELECT COUNT(*) FROM sys_user u JOIN sys_user_work_time_repair r ON r.user_id=u.id
                        WHERE u.work_start_time IS NULL AND u.work_end_time IS NULL AND u.updater=0
                          AND u.update_time=r.repaired_at AND r.repaired_at IS NOT NULL
                          AND r.original_updater=42
                          AND r.original_update_time='2020-01-02 03:04:05.678'
                        """, Integer.class)).isEqualTo(6);
                for (int i = 0; i < 6; i++) {
                    var archived = fixture.queryForMap("""
                            SELECT CAST(work_start_time AS CHAR) start_value, CAST(work_end_time AS CHAR) end_value
                            FROM sys_user_work_time_repair WHERE user_id=?
                            """, base + i);
                    assertThat(archived.get("start_value")).isEqualTo(times[i][0]);
                    assertThat(archived.get("end_value")).isEqualTo(times[i][1]);
                }
                var repairedRows = fixture.queryForList("SELECT * FROM sys_user ORDER BY id");
                String archiveQuery = """
                        SELECT user_id,CAST(work_start_time AS CHAR) start_value,
                          CAST(work_end_time AS CHAR) end_value,original_updater,original_update_time,
                          captured_at,repaired_at FROM sys_user_work_time_repair ORDER BY user_id
                        """;
                var archives = fixture.queryForList(archiveQuery);
                new ResourceDatabasePopulator(new ClassPathResource("db/migration/system/V4__repair_invalid_user_work_time.sql"))
                        .execute(source);
                assertThat(fixture.queryForList("SELECT * FROM sys_user ORDER BY id")).isEqualTo(repairedRows);
                assertThat(fixture.queryForList(archiveQuery)).isEqualTo(archives);

                // 将升级后的完整行作为主隔离库夹具，使用生产装配的用例验证恢复与维护。
                jdbcTemplate.update("INSERT INTO sys_user SELECT * FROM `" + schema + "`.sys_user WHERE id=?", base);
                assertThat(onlineStatusApi.getWorkTimeRange(base, LocalDate.of(2026, 11, 2)).overridden()).isFalse();
                assertThat(userService.updateUser(timeUpdate(base, null, null))).isTrue();
                assertThat(userService.updateUser(timeUpdate(base, LocalTime.of(8, 0), LocalTime.of(16, 0)))).isTrue();
                assertThat(userService.updateUserStatus(base, 1)).isTrue();
                userService.deleteUser(base);
                assertThat(userService.getUser(base)).isEmpty();
            } finally {
                assertThat(jdbcTemplate.queryForObject("SELECT @@server_uuid", String.class)).isEqualTo(serverId);
                jdbcTemplate.execute("DROP DATABASE `" + schema + "`");
            }
        }
    }

    private boolean assignLeader(long dept, long leader) {
        return deptService.updateDept(new com.codecodify.crm.core.modules.system.dept.application.dto.DeptUpdateCommand(
                dept, com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.absent(),
                com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.absent(),
                com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.of(leader),
                com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.absent(),
                com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange.absent()));
    }

    private static <T> T await(Future<T> future) {
        try {
            return future.get(10, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("用户引用并发测试被中断", exception);
        } catch (Exception exception) {
            throw new AssertionError("用户引用并发操作未正常完成", exception);
        }
    }
}
