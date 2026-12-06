package com.codecodify.crm.core.modules.system.auth.support;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.datapermission.application.BizMemberService;
import com.codecodify.crm.core.modules.system.datapermission.application.DataScopeResolver;
import com.codecodify.crm.core.modules.system.datapermission.application.dto.BizMemberItem;
import com.codecodify.crm.core.modules.system.dept.application.DeptApplicationService;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptCreateCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.AssignDataScopeCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.CreateMenuCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.UpdateMenuCommand;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.auth.application.AdminProvisioningService;
import com.codecodify.crm.core.modules.system.role.application.RoleManagementService;
import com.codecodify.crm.core.modules.system.role.application.RolePermissionService;
import com.codecodify.crm.core.modules.system.role.application.UserRoleService;
import com.codecodify.crm.core.modules.system.role.application.dto.AssignMenuCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.AssignUserRoleCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.CreateRoleCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.UpdateRoleCommand;
import com.codecodify.crm.core.modules.system.security.TokenAuthentication;
import com.codecodify.crm.core.modules.system.user.application.UserApplicationService;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand;
import com.codecodify.crm.testing.system.DeptItApplication;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/**
 * 角色管理、授权与迁移在新建 MySQL 8.0 库上的验证。与 AuthIT 共用上下文，避免重复建库。
 */
@SpringBootTest(classes = {DeptItApplication.class, AuthIT.PaginationConfiguration.class},
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.datasource.url=${crm.auth-it.url}",
                "crm.system.security.admin-initial-password=Admin@Init1"})
@ActiveProfiles("mysql-it")
@ContextConfiguration(initializers = AuthItDatabaseInitializer.class)
class RolePermissionIT {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired RoleManagementService roleManagement;
    @Autowired UserRoleService userRoles;
    @Autowired RolePermissionService rolePermission;
    @Autowired UserApplicationService userService;
    @Autowired UserApi userApi;
    @Autowired AdminProvisioningService adminProvisioning;
    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired DataSource dataSource;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired Environment environment;
    @Autowired AuthTestDatabase ownedDatabase;
    @Autowired DeptApplicationService deptService;
    @Autowired BizMemberService bizMembers;
    @Autowired DataPermissionApi dataPermission;
    @Autowired DataScopeResolver dataScopeResolver;

    @BeforeEach
    void databaseIsTheDedicatedAuthSchema() {
        String database = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);
        assertThat(database).isEqualTo(environment.getProperty("crm.auth-it.database")).isNotEqualTo("crm");
    }

    @AfterEach
    void cleanup() throws Exception {
        SecurityContextHolder.clearContext();
        ownedDatabase.cleanup(dataSource);
    }

    @Test
    void freshDatabaseGrantsBossThePhaseMenus() {
        assertThat(jdbcTemplate.queryForList("SELECT perms FROM sys_menu WHERE id BETWEEN 11 AND 17 ORDER BY id", String.class))
                .containsExactly("system:role:query", "system:role:create", "system:role:update", "system:role:delete",
                        "system:role:assign-menu", "system:menu:query", "system:permission:assign-user-role");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_role_menu WHERE role_id=1 AND menu_id BETWEEN 11 AND 17 AND deleted_millis=0",
                Integer.class)).isEqualTo(7);
    }

    @Test
    void unchangedMenuSetDoesNotWriteAndStaleExpectedSetRollsBack() {
        actAsAdmin();
        long roleId = roleManagement.createRole(new CreateRoleCommand(code(), "只读部门", 0, null));
        roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.of(), Set.of(7L)));
        Long relationId = jdbcTemplate.queryForObject(
                "SELECT id FROM sys_role_menu WHERE role_id=? AND menu_id=7 AND deleted_millis=0", Long.class, roleId);
        var updated = jdbcTemplate.queryForObject(
                "SELECT update_time FROM sys_role_menu WHERE id=?", java.sql.Timestamp.class, relationId);
        roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.of(), Set.of(7L)));
        assertThat(jdbcTemplate.queryForObject("SELECT id FROM sys_role_menu WHERE role_id=? AND deleted_millis=0",
                Long.class, roleId)).isEqualTo(relationId);
        assertThat(jdbcTemplate.queryForObject("SELECT update_time FROM sys_role_menu WHERE id=?",
                java.sql.Timestamp.class, relationId)).isEqualTo(updated);
        assertThatThrownBy(() -> roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.of(), Set.of(7L, 8L))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.SYSTEM_CONCURRENT_MODIFICATION));
        assertThat(activeMenus(roleId)).containsExactly(7L);
    }

    @Test
    void presetBossAndInUseRolesRejectForbiddenChanges() {
        actAsAdmin();
        long adminId = adminId();
        assertThatThrownBy(() -> roleManagement.deleteRole(2L)).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_PRESET_PROTECTED));
        assertThatThrownBy(() -> roleManagement.updateRole(new UpdateRoleCommand(1L, "老板", 1, 1, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_PRESET_PROTECTED));
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM sys_role WHERE id=1", Integer.class)).isZero();
        long roleId = roleManagement.createRole(new CreateRoleCommand(code(), "在用角色", 0, null));
        long employee = employee("busy");
        userRoles.assignUserRole(new AssignUserRoleCommand(employee, Set.of(), Set.of(roleId)));
        assertThatThrownBy(() -> roleManagement.deleteRole(roleId)).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_REFERENCED_BY_USER));
        assertThat(jdbcTemplate.queryForObject("SELECT deleted_millis FROM sys_role WHERE id=?", Long.class, roleId)).isZero();
        assertThatThrownBy(() -> userService.updateUserStatus(adminId, 1)).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.INITIAL_ADMIN_PROTECTED));
        assertThatThrownBy(() -> userApi.disableUser(adminId)).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.INITIAL_ADMIN_PROTECTED));
        assertThatThrownBy(() -> userService.deleteUser(adminId)).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.INITIAL_ADMIN_PROTECTED));
        assertThatThrownBy(() -> userRoles.assignUserRole(new AssignUserRoleCommand(adminId, Set.of(1L), Set.of())))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.INITIAL_ADMIN_PROTECTED));
        assertThat(jdbcTemplate.queryForObject("SELECT status FROM sys_user WHERE id=?", Integer.class, adminId)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_user_role WHERE user_id=? AND role_id=1 AND deleted_millis=0",
                Integer.class, adminId)).isEqualTo(1);
    }

    @Test
    void assignmentRejectsBossBindingDisabledUsersAndPermissionsOutsideTheOperator() {
        actAsAdmin();
        long employee = employee("limited");
        long roleId = roleManagement.createRole(new CreateRoleCommand(code(), "普通角色", 0, null));
        assertThatThrownBy(() -> userRoles.assignUserRole(new AssignUserRoleCommand(employee, Set.of(), Set.of(1L))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_BOSS_ASSIGN_FORBIDDEN));
        assertThat(activeRoles(employee)).isEmpty();
        userService.updateUserStatus(employee, 1);
        assertThatThrownBy(() -> userRoles.assignUserRole(new AssignUserRoleCommand(employee, Set.of(), Set.of(roleId))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_DISABLED));
        userService.updateUserStatus(employee, 0);
        userRoles.assignUserRole(new AssignUserRoleCommand(employee, Set.of(), Set.of(roleId)));
        userService.updateUserStatus(employee, 1);
        userRoles.assignUserRole(new AssignUserRoleCommand(employee, Set.of(roleId), Set.of()));
        assertThat(activeRoles(employee)).isEmpty();
        assertThatThrownBy(() -> roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.of(), Set.of(12L))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_ASSIGN_INVALID));
        assertThat(activeMenus(roleId)).isEmpty();
        jdbcTemplate.update("UPDATE sys_menu SET status=1 WHERE id=7");
        try {
            assertThatThrownBy(() -> roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.of(), Set.of(9L))))
                    .isInstanceOfSatisfying(BusinessException.class,
                            ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_ASSIGN_INVALID));
            assertThat(activeMenus(roleId)).isEmpty();
        } finally {
            jdbcTemplate.update("UPDATE sys_menu SET status=0 WHERE id=7");
        }
        roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.of(), Set.of(9L)));
        roleManagement.updateRole(new UpdateRoleCommand(roleId, "普通角色", 0, 1, null));
        jdbcTemplate.update("UPDATE sys_role_menu SET deleted_millis=? WHERE role_id=1 AND menu_id=9 AND deleted_millis=0",
                System.currentTimeMillis());
        try {
            assertThatThrownBy(() -> roleManagement.updateRole(new UpdateRoleCommand(roleId, "普通角色", 0, 0, null)))
                    .isInstanceOfSatisfying(BusinessException.class,
                            ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_ASSIGN_INVALID));
            assertThat(jdbcTemplate.queryForObject("SELECT status FROM sys_role WHERE id=?", Integer.class, roleId)).isEqualTo(1);
        } finally {
            jdbcTemplate.update("UPDATE sys_role_menu SET deleted_millis=0 WHERE role_id=1 AND menu_id=9");
        }
    }

    @Test
    void disabledRoleGrantsNothingUntilEnabledAgain() {
        actAsAdmin();
        long roleId = roleManagement.createRole(new CreateRoleCommand(code(), "暂停角色", 0, null));
        roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.of(), Set.of(7L)));
        long employee = employee("paused");
        userRoles.assignUserRole(new AssignUserRoleCommand(employee, Set.of(), Set.of(roleId)));
        roleManagement.updateRole(new UpdateRoleCommand(roleId, "暂停角色", 0, 1, null));
        assertThat(rolePermission.loadEffective(employee).permissions()).doesNotContain("system:dept:query");
        assertThat(activeRoles(employee)).containsExactly(roleId);
        roleManagement.updateRole(new UpdateRoleCommand(roleId, "暂停角色", 0, 0, null));
        assertThat(rolePermission.loadEffective(employee).permissions()).contains("system:dept:query");
    }

    @Test
    void repeatedUnbindUsesDistinctDeletedMillis() {
        actAsAdmin();
        long roleId = roleManagement.createRole(new CreateRoleCommand(code(), "反复授权", 0, null));
        roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.of(), Set.of(7L)));
        roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.of(7L), Set.of()));
        long first = jdbcTemplate.queryForObject(
                "SELECT deleted_millis FROM sys_role_menu WHERE role_id=? AND menu_id=7", Long.class, roleId);
        jdbcTemplate.update("""
                INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater, deleted_millis)
                VALUES (?, ?, 7, 0, 0, ?)
                """, first + 10, roleId, first + 10_000);
        roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.of(), Set.of(7L)));
        roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.of(7L), Set.of()));
        assertThat(jdbcTemplate.queryForList(
                "SELECT deleted_millis FROM sys_role_menu WHERE role_id=? AND menu_id=7 AND deleted_millis<>0",
                Long.class, roleId)).hasSize(3).doesNotHaveDuplicates();
        assertThat(activeMenus(roleId)).isEmpty();
    }

    @Test
    void concurrentMenuSavesLetOneCommitAndTheOtherConflict() throws Exception {
        actAsAdmin();
        long roleId = roleManagement.createRole(new CreateRoleCommand(code(), "并发菜单", 0, null));
        roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.of(), Set.of(7L)));
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(3)) {
            Future<?> holder = executor.submit(() -> holdRow("sys_role", 1L, locked, release));
            assertThat(locked.await(8, TimeUnit.SECONDS)).isTrue();
            Future<?> first = executor.submit(() -> {
                actAsAdmin();
                roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.of(7L), Set.of(7L, 8L)));
            });
            Future<?> second = executor.submit(() -> {
                actAsAdmin();
                roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.of(7L), Set.of(7L, 9L)));
            });
            assertLockWait();
            release.countDown();
            holder.get(15, TimeUnit.SECONDS);
            int conflicts = 0;
            for (Future<?> task : java.util.List.of(first, second)) {
                try {
                    task.get(15, TimeUnit.SECONDS);
                } catch (ExecutionException error) {
                    assertCode(error, SystemErrorCodes.SYSTEM_CONCURRENT_MODIFICATION);
                    conflicts++;
                }
            }
            assertThat(conflicts).isEqualTo(1);
        } finally {
            release.countDown();
        }
        java.util.List<Long> saved = activeMenus(roleId);
        assertThat(saved).isIn(java.util.List.of(7L, 8L), java.util.List.of(7L, 9L));
        actAsAdmin();
        roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.copyOf(saved), Set.copyOf(saved)));
        assertThat(activeMenus(roleId)).isEqualTo(saved);
    }

    @Test
    void losingBossDuringSaveDeniesTheWrite() throws Exception {
        actAsAdmin();
        long roleId = roleManagement.createRole(new CreateRoleCommand(code(), "撤权竞争", 0, null));
        roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.of(), Set.of(7L)));
        long deputy = employee("deputy");
        jdbcTemplate.update("INSERT INTO sys_user_role (id, user_id, role_id, creator, updater) VALUES (?, ?, 1, 0, 0)",
                9_000_000_000_000L + deputy, deputy);
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<?> revoke = executor.submit(() -> tx.executeWithoutResult(status -> {
                jdbcTemplate.queryForObject("SELECT id FROM sys_role WHERE id=1 FOR UPDATE", Long.class);
                locked.countDown();
                await(release, "BOSS 锁没有被释放");
                jdbcTemplate.update("""
                        UPDATE sys_user_role SET deleted_millis=? WHERE user_id=? AND role_id=1 AND deleted_millis=0
                        """, System.currentTimeMillis(), deputy);
            }));
            assertThat(locked.await(8, TimeUnit.SECONDS)).isTrue();
            Future<?> save = executor.submit(() -> {
                actAs(deputy);
                roleManagement.assignMenu(new AssignMenuCommand(roleId, Set.of(7L), Set.of(7L, 8L)));
            });
            assertLockWait();
            release.countDown();
            revoke.get(15, TimeUnit.SECONDS);
            assertThatThrownBy(() -> save.get(15, TimeUnit.SECONDS)).satisfies(error ->
                    assertThat(cause(error)).isInstanceOf(AccessDeniedException.class));
        } finally {
            release.countDown();
        }
        assertThat(activeMenus(roleId)).containsExactly(7L);
    }

    @Test
    void deletingUserBlocksAssignmentUntilTheUserIsGone() throws Exception {
        actAsAdmin();
        long employee = employee("vanishing");
        long roleId = roleManagement.createRole(new CreateRoleCommand(code(), "待分配", 0, null));
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<?> delete = executor.submit(() -> tx.executeWithoutResult(status -> {
                actAsAdmin();
                jdbcTemplate.queryForObject("SELECT id FROM sys_user WHERE id=? FOR UPDATE", Long.class, employee);
                locked.countDown();
                await(release, "用户行锁没有被释放");
                userService.deleteUser(employee);
            }));
            assertThat(locked.await(8, TimeUnit.SECONDS)).isTrue();
            Future<?> assign = executor.submit(() -> {
                actAsAdmin();
                userRoles.assignUserRole(new AssignUserRoleCommand(employee, Set.of(), Set.of(roleId)));
            });
            assertLockWait();
            release.countDown();
            delete.get(15, TimeUnit.SECONDS);
            assertThatThrownBy(() -> assign.get(15, TimeUnit.SECONDS)).satisfies(error ->
                    assertCode(error, SystemErrorCodes.USER_NOT_FOUND));
        } finally {
            release.countDown();
        }
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_user_role WHERE user_id=? AND deleted_millis=0", Integer.class, employee)).isZero();
    }

    @Test
    void deletingRoleBlocksAssignmentUntilTheRoleIsGone() throws Exception {
        actAsAdmin();
        long roleId = roleManagement.createRole(new CreateRoleCommand(code(), "待删除", 0, null));
        long employee = employee("waiting");
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<?> delete = executor.submit(() -> tx.executeWithoutResult(status -> {
                actAsAdmin();
                jdbcTemplate.queryForObject("SELECT id FROM sys_role WHERE id=1 FOR UPDATE", Long.class);
                locked.countDown();
                await(release, "BOSS 锁没有被释放");
                roleManagement.deleteRole(roleId);
            }));
            assertThat(locked.await(8, TimeUnit.SECONDS)).isTrue();
            Future<?> assign = executor.submit(() -> {
                actAsAdmin();
                userRoles.assignUserRole(new AssignUserRoleCommand(employee, Set.of(), Set.of(roleId)));
            });
            assertLockWait();
            release.countDown();
            delete.get(15, TimeUnit.SECONDS);
            assertThatThrownBy(() -> assign.get(15, TimeUnit.SECONDS)).satisfies(error ->
                    assertCode(error, SystemErrorCodes.ROLE_ASSIGN_INVALID));
        } finally {
            release.countDown();
        }
        assertThat(activeRoles(employee)).isEmpty();
        assertThat(jdbcTemplate.queryForObject("SELECT deleted_millis FROM sys_role WHERE id=?", Long.class, roleId))
                .isPositive();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void assignmentRejectsRoleDisabledOrDeletedAfterSnapshot(boolean delete) {
        actAsAdmin();
        long role = roleManagement.createRole(new CreateRoleCommand(code(), "初始启用", 0, null));
        long user = employee("snapshot");

        assertThatThrownBy(() -> afterConcurrentCommit(() -> {
            actAsAdmin();
            if (delete) {
                roleManagement.deleteRole(role);
            } else {
                roleManagement.updateRole(new UpdateRoleCommand(role, "已禁用", 0, 1, null));
            }
        }, () -> userRoles.assignUserRole(new AssignUserRoleCommand(user, Set.of(), Set.of(role)))))
                .satisfies(error -> assertCode(error, SystemErrorCodes.ROLE_ASSIGN_INVALID));

        assertThat(activeRoles(user)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void initialAdminCreatedAfterSnapshotCannotBeDisabledOrDeleted(boolean delete) {
        long previousAdmin = adminId();
        jdbcTemplate.update("UPDATE sys_user SET username='role-it-previous-admin' WHERE id=?", previousAdmin);
        AtomicLong newAdmin = new AtomicLong();
        try {
            assertThatThrownBy(() -> afterConcurrentCommit(() -> {
                adminProvisioning.afterSingletonsInstantiated();
                newAdmin.set(adminId());
            }, () -> {
                if (delete) {
                    userService.deleteUser(newAdmin.get());
                } else {
                    userApi.disableUser(newAdmin.get());
                }
            })).satisfies(error -> assertCode(error, SystemErrorCodes.INITIAL_ADMIN_PROTECTED));

            assertThat(jdbcTemplate.queryForObject("""
                    SELECT COUNT(*) FROM sys_user WHERE id=? AND status=0 AND deleted_millis=0
                    """, Integer.class, newAdmin.get())).isEqualTo(1);
            assertThat(activeRoles(newAdmin.get())).containsExactly(1L);
        } finally {
            jdbcTemplate.update("""
                    DELETE FROM sys_user_role WHERE user_id IN
                    (SELECT id FROM sys_user WHERE username='admin' AND id<>?)
                    """, previousAdmin);
            jdbcTemplate.update("DELETE FROM sys_user WHERE username='admin' AND id<>?", previousAdmin);
            jdbcTemplate.update("UPDATE sys_user SET username='admin' WHERE id=?", previousAdmin);
        }
    }

    @Test
    void roleDeleteChecksNewReferenceFromUserCreatedAfterSnapshot() {
        actAsAdmin();
        long role = roleManagement.createRole(new CreateRoleCommand(code(), "检查新引用", 0, null));
        AtomicLong user = new AtomicLong();

        assertThatThrownBy(() -> afterConcurrentCommit(() -> {
            actAsAdmin();
            user.set(employee("newreference"));
            userRoles.assignUserRole(new AssignUserRoleCommand(user.get(), Set.of(), Set.of(role)));
        }, () -> roleManagement.deleteRole(role)))
                .satisfies(error -> assertCode(error, SystemErrorCodes.ROLE_REFERENCED_BY_USER));

        assertThat(activeRoles(user.get())).containsExactly(role);
    }

    @Test
    void roleDeleteRejectsReferenceWithoutWaitingForUserRow() {
        actAsAdmin();
        long role = roleManagement.createRole(new CreateRoleCommand(code(), "已有引用", 0, null));
        long user = employee("lockedreference");
        userRoles.assignUserRole(new AssignUserRoleCommand(user, Set.of(), Set.of(role)));

        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            new TransactionTemplate(transactionManager).executeWithoutResult(transaction -> {
                jdbcTemplate.queryForObject("SELECT id FROM sys_user WHERE id=? FOR UPDATE", Long.class, user);
                Future<?> deleteRole = executor.submit(() -> {
                    actAsAdmin();
                    roleManagement.deleteRole(role);
                });
                assertThatThrownBy(() -> deleteRole.get(5, TimeUnit.SECONDS))
                        .satisfies(error -> assertCode(error, SystemErrorCodes.ROLE_REFERENCED_BY_USER));
                userService.deleteUser(user);
            });
        }

        assertThat(activeRoles(user)).isEmpty();
        roleManagement.deleteRole(role);
        assertThat(jdbcTemplate.queryForObject("SELECT deleted_millis FROM sys_role WHERE id=?", Long.class, role))
                .isPositive();
    }

    @Test
    void roleDeleteIgnoresLegacyReferenceFromDeletedUser() {
        actAsAdmin();
        long role = roleManagement.createRole(new CreateRoleCommand(code(), "遗留关联", 0, null));
        long user = employee("deletedreference");
        userService.deleteUser(user);
        jdbcTemplate.update("INSERT INTO sys_user_role (id,user_id,role_id) VALUES (88001,?,?)", user, role);

        roleManagement.deleteRole(role);

        assertThat(jdbcTemplate.queryForObject("SELECT deleted_millis FROM sys_role WHERE id=?", Long.class, role))
                .isPositive();
    }

    @Test
    void v6UpgradeAddsMenusWithoutChangingEarlierChecksumsAndConflictRollsBack() throws Exception {
        var settings = AuthTestDatabase.Settings.from(environment);
        String serverId = jdbcTemplate.queryForObject("SELECT @@server_uuid", String.class);
        String upgraded = sideSchema(settings, serverId, "upgrade", (source, flyway) -> {
            flyway.target("6").load().migrate();
            var fixture = new JdbcTemplate(source);
            fixture.update("INSERT INTO sys_user (id, username, password, nickname) VALUES (88001, 'upgrade-sentinel', 'hash', '升级校验用户')");
            var history = fixture.queryForList(
                    "SELECT version, checksum FROM flyway_schema_history WHERE version <= '6' ORDER BY installed_rank");
            Flyway.configure().dataSource(source).locations("classpath:db/migration/system").load().migrate();
            assertThat(fixture.queryForList(
                    "SELECT version, checksum FROM flyway_schema_history WHERE version <= '6' ORDER BY installed_rank"))
                    .isEqualTo(history);
            assertThat(fixture.queryForObject("SELECT nickname FROM sys_user WHERE id=88001", String.class)).isEqualTo("升级校验用户");
            assertThat(fixture.queryForObject("SELECT perms FROM sys_menu WHERE id=2", String.class)).isEqualTo("system:user:query");
            assertThat(fixture.queryForObject("SELECT data_scope FROM sys_role WHERE id=1", Integer.class)).isEqualTo(1);
            assertThat(fixture.queryForObject("SELECT COUNT(*) FROM sys_menu WHERE id BETWEEN 11 AND 17", Integer.class)).isEqualTo(7);
        });
        assertThat(upgraded).startsWith("crm_auth_it_");
        String conflicted = sideSchema(settings, serverId, "conflict", (source, flyway) -> {
            flyway.target("6").load().migrate();
            var fixture = new JdbcTemplate(source);
            fixture.update("""
                    INSERT INTO sys_menu (id, parent_id, name, type, perms, sort, status, creator, updater)
                    VALUES (11, 1, '占用', 2, 'custom:occupied', 1, 0, 0, 0)
                    """);
            assertThatThrownBy(() -> Flyway.configure().dataSource(source)
                    .locations("classpath:db/migration/system").load().migrate()).isInstanceOf(RuntimeException.class);
            assertThat(fixture.queryForObject("SELECT perms FROM sys_menu WHERE id=11", String.class)).isEqualTo("custom:occupied");
            assertThat(fixture.queryForObject("SELECT COUNT(*) FROM sys_menu WHERE id BETWEEN 12 AND 17", Integer.class)).isZero();
            assertThat(fixture.queryForObject("SELECT COUNT(*) FROM sys_role_menu WHERE id BETWEEN 11 AND 17", Integer.class)).isZero();
        });
        assertThat(conflicted).isNotEqualTo(upgraded);
    }

    @Test
    void bizMemberRowsStayUniqueAndCanBeSharedAgainAfterRemoval() {
        long member = employee("biz-member");
        bizMembers.addMember("customer", 9001L, member, BizMemberItem.READ_ONLY);
        bizMembers.addMember("customer", 9001L, member, BizMemberItem.READ_WRITE);
        assertThat(bizMembers.getMembers("customer", 9001L))
                .extracting(BizMemberItem::userId, BizMemberItem::permissionLevel)
                .containsExactly(tuple(member, BizMemberItem.READ_WRITE));
        bizMembers.removeMember("customer", 9001L, member);
        assertThat(bizMembers.findPermissionLevel("customer", 9001L, member)).isEmpty();
        bizMembers.addMember("customer", 9001L, member, BizMemberItem.READ_ONLY);
        assertThat(bizMembers.findPermissionLevel("customer", 9001L, member)).contains(BizMemberItem.READ_ONLY);
        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM sys_biz_member
                WHERE biz_type = 'customer' AND biz_id = 9001 AND deleted_millis = 0
                """, Integer.class)).isEqualTo(1);
    }

    @Test
    void dataPermissionApiCombinesOwnershipMembershipAndFunctionPermission() {
        actAsAdmin();
        long owner = employee("biz-owner");
        long staff = employee("biz-staff");
        long role = roleManagement.createRole(new CreateRoleCommand(code(), "本人客户", 0, null));
        grantPermissionThroughMenu(role, "crm:customer:query");
        grantPermissionThroughMenu(role, "crm:customer:update");
        bindRole(staff, role);
        authenticate(loginUser(staff, null, "crm:customer:query", "crm:customer:update"));
        var own = new ResourcePermissionContext("customer", 9101L, staff, null);
        var foreign = new ResourcePermissionContext("customer", 9102L, owner, null);

        dataPermission.checkReadPermission(own, "crm:customer:query");
        dataPermission.checkWritePermission(own, "crm:customer:update");
        assertThatThrownBy(() -> dataPermission.checkReadPermission(foreign, "crm:customer:query"))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(dataPermission.getMyPermissionLevel(foreign)).isNull();

        bizMembers.addMember("customer", 9102L, staff, BizMemberItem.READ_ONLY);
        dataPermission.checkReadPermission(foreign, "crm:customer:query");
        assertThat(dataPermission.getMyPermissionLevel(foreign)).isEqualTo(BizMemberItem.READ_ONLY);
        assertThatThrownBy(() -> dataPermission.checkWritePermission(foreign, "crm:customer:update"))
                .isInstanceOf(AccessDeniedException.class);

        bizMembers.addMember("customer", 9102L, staff, BizMemberItem.READ_WRITE);
        dataPermission.checkWritePermission(foreign, "crm:customer:update");
        assertThat(dataPermission.getMyPermissionLevel(foreign)).isEqualTo(BizMemberItem.READ_WRITE);

        bizMembers.removeMember("customer", 9102L, staff);
        assertThatThrownBy(() -> dataPermission.checkReadPermission(foreign, "crm:customer:query"))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(dataPermission.getMyPermissionLevel(foreign)).isNull();
    }

    @Test
    void deptScopesComeFromRoleTablesAndDepartmentTree() {
        actAsAdmin();
        long deptA = deptService.createDept(new DeptCreateCommand("QA部门A", 100L, null, 0, 0));
        long deptA1 = deptService.createDept(new DeptCreateCommand("QA部门A1", deptA, null, 0, 0));
        long deptB = deptService.createDept(new DeptCreateCommand("QA部门B", 100L, null, 0, 0));
        long subtreeRole = roleManagement.createRole(new CreateRoleCommand(code(), "本部门及以下", 0, null));
        roleManagement.assignDataScope(new AssignDataScopeCommand(subtreeRole, 4, Set.of()));
        long customRole = roleManagement.createRole(new CreateRoleCommand(code(), "指定部门", 0, null));
        roleManagement.assignDataScope(new AssignDataScopeCommand(customRole, 2, Set.of(deptB)));
        grantPermissionThroughMenu(subtreeRole, "crm:order:query");
        grantPermissionThroughMenu(customRole, "crm:order:query");
        long subtreeUser = employeeIn("subtree", deptA);
        long customUser = employeeIn("custom", deptA);
        bindRole(subtreeUser, subtreeRole);
        bindRole(customUser, customRole);

        assertThat(dataScopeResolver.resolve(loginUser(subtreeUser, deptA, "crm:order:query"), "crm:order:query").deptIds())
                .containsExactlyInAnyOrder(deptA, deptA1);
        assertThat(dataScopeResolver.resolve(loginUser(customUser, deptA, "crm:order:query"), "crm:order:query").deptIds())
                .containsExactly(deptB);

        authenticate(loginUser(customUser, deptA, "crm:order:query"));
        dataPermission.checkReadPermission(
                new ResourcePermissionContext("order", 9201L, 99_001L, deptB), "crm:order:query");
        assertThatThrownBy(() -> dataPermission.checkReadPermission(
                new ResourcePermissionContext("order", 9202L, 99_001L, deptA), "crm:order:query"))
                .isInstanceOf(AccessDeniedException.class);

        actAsAdmin();
        roleManagement.assignDataScope(new AssignDataScopeCommand(customRole, 3, Set.of()));
        assertThat(roleManagement.getRole(customRole).deptIds()).isEmpty();
        assertThat(dataScopeResolver.resolve(loginUser(customUser, deptA, "crm:order:query"), "crm:order:query").deptIds())
                .containsExactly(deptA);
    }

    @Test
    void departmentReferencedByRoleScopeCannotBeDeletedUntilReleased() {
        actAsAdmin();
        long dept = deptService.createDept(new DeptCreateCommand("QA部门C", 100L, null, 0, 0));
        long role = roleManagement.createRole(new CreateRoleCommand(code(), "引用部门", 0, null));
        roleManagement.assignDataScope(new AssignDataScopeCommand(role, 2, Set.of(dept)));
        assertThatThrownBy(() -> deptService.deleteDept(dept)).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_DATA_SCOPE_DEPT_REFERENCED));
        assertThat(deptService.getDept(dept)).isPresent();
        roleManagement.assignDataScope(new AssignDataScopeCommand(role, 5, Set.of()));
        deptService.deleteDept(dept);
        assertThat(deptService.getDept(dept)).isEmpty();
    }

    @Test
    void roleScopeRejectsBossChangesAndUnknownDepartments() {
        actAsAdmin();
        assertThatThrownBy(() -> roleManagement.assignDataScope(new AssignDataScopeCommand(1L, 2, Set.of(100L))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_PRESET_PROTECTED));
        assertThat(jdbcTemplate.queryForObject("SELECT data_scope FROM sys_role WHERE id=1", Integer.class)).isEqualTo(1);
        long role = roleManagement.createRole(new CreateRoleCommand(code(), "范围校验", 0, null));
        assertThatThrownBy(() -> roleManagement.assignDataScope(new AssignDataScopeCommand(role, 2, Set.of(999_999_999L))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_NOT_FOUND));
        assertThat(roleManagement.getRole(role).dataScope()).isEqualTo(5);
        roleManagement.assignDataScope(new AssignDataScopeCommand(role, 2, Set.of(100L)));
        assertThat(roleManagement.getRole(role).deptIds()).containsExactly(100L);
        roleManagement.assignDataScope(new AssignDataScopeCommand(role, 3, Set.of()));
        assertThat(roleManagement.getRole(role).dataScope()).isEqualTo(3);
        assertThat(roleManagement.getRole(role).deptIds()).isEmpty();
    }

    @Test
    void menuMaintenanceKeepsTreeConsistentAndRevokesGrantsOnDelete() {
        actAsAdmin();
        long directory = roleManagement.createMenu(new CreateMenuCommand(0L, "QA目录", 1, null, "qa", null, 0, 0));
        long page = roleManagement.createMenu(
                new CreateMenuCommand(directory, "QA页面", 2, "crm:qa:page", "qa/page", null, 1, 0));
        roleManagement.updateMenu(
                new UpdateMenuCommand(page, directory, "QA页面改", 2, "crm:qa:page", "qa/page", null, 1, 0));
        assertThat(jdbcTemplate.queryForObject("SELECT name FROM sys_menu WHERE id=?", String.class, page))
                .isEqualTo("QA页面改");
        assertThatThrownBy(() -> roleManagement.updateMenu(
                new UpdateMenuCommand(directory, page, "QA目录", 1, null, "qa", null, 0, 0)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.MENU_PARENT_CYCLIC));
        assertThatThrownBy(() -> roleManagement.deleteMenu(directory)).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.MENU_HAS_CHILDREN));
        assertThatThrownBy(() -> roleManagement.deleteMenu(7L)).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.MENU_PRESET_PROTECTED));
        assertThatThrownBy(() -> roleManagement.createMenu(
                new CreateMenuCommand(999_999_999L, "QA孤儿", 2, "crm:qa:orphan", null, null, 0, 0)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.MENU_PARENT_NOT_FOUND));
        long button = roleManagement.createMenu(
                new CreateMenuCommand(0L, "QA按钮", 3, "crm:qa:button", null, null, 0, 0));
        assertThatThrownBy(() -> roleManagement.createMenu(
                new CreateMenuCommand(button, "QA子级", 2, "crm:qa:child", null, null, 0, 0)))
                .isInstanceOf(InvalidParameterException.class);
        roleManagement.deleteMenu(button);
        long role = roleManagement.createRole(new CreateRoleCommand(code(), "菜单撤销", 0, null));
        jdbcTemplate.update("INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES (?, ?, ?, 0, 0)",
                nextId(), role, page);
        roleManagement.deleteMenu(page);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_role_menu WHERE menu_id=? AND deleted_millis=0", Integer.class, page)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT deleted_millis FROM sys_menu WHERE id=?", Long.class, page))
                .isPositive();
        roleManagement.deleteMenu(directory);
    }

    @Test
    void userRoleAssignmentCannotExceedTheOperatorPermissions() {
        actAsAdmin();
        long employee = employee("ceiling");
        long role = roleManagement.createRole(new CreateRoleCommand(code(), "超出权限", 0, null));
        grantPermissionThroughMenu(role, "crm:customer:query");
        assertThatThrownBy(() -> userRoles.assignUserRole(new AssignUserRoleCommand(employee, Set.of(), Set.of(role))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_ASSIGN_INVALID));
        assertThat(activeRoles(employee)).isEmpty();
    }

    private String sideSchema(AuthTestDatabase.Settings settings, String serverId, String kind,
                              SchemaStep step) throws Exception {
        java.net.URI uri = java.net.URI.create(settings.url().substring("jdbc:".length()));
        String schema = "crm_auth_it_" + kind + "_" + UUID.randomUUID().toString().replace("-", "");
        String url = "jdbc:mysql://" + uri.getRawAuthority() + "/" + schema
                + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
        jdbcTemplate.execute("CREATE DATABASE `" + schema + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        var source = new DriverManagerDataSource(url, settings.username(), settings.password());
        try {
            step.run(source, Flyway.configure().dataSource(source).locations("classpath:db/migration/system"));
            return schema;
        } finally {
            assertThat(jdbcTemplate.queryForObject("SELECT @@server_uuid", String.class)).isEqualTo(serverId);
            jdbcTemplate.execute("DROP DATABASE `" + schema + "`");
        }
    }

    private void holdRow(String table, long id, CountDownLatch locked, CountDownLatch release) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            jdbcTemplate.queryForObject("SELECT id FROM " + table + " WHERE id=? FOR UPDATE", Long.class, id);
            locked.countDown();
            await(release, table + " 行锁没有被释放");
        });
    }

    private void afterConcurrentCommit(Runnable concurrentChange, Runnable action) {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            tx.executeWithoutResult(transaction -> {
                jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_user_role", Long.class);
                try {
                    executor.submit(concurrentChange).get(10, TimeUnit.SECONDS);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("等待并发事务时被中断", exception);
                } catch (ExecutionException | TimeoutException exception) {
                    throw new AssertionError("并发事务未成功提交", exception);
                }
                action.run();
            });
        }
    }

    private static void await(CountDownLatch release, String timeoutMessage) {
        try {
            if (!release.await(8, TimeUnit.SECONDS)) {
                throw new IllegalStateException(timeoutMessage);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }

    private void assertLockWait() throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        while (System.nanoTime() < deadline) {
            Thread.sleep(100);
            Integer waiting = jdbcTemplate.queryForObject("""
                    SELECT (SELECT COUNT(*) FROM information_schema.innodb_trx WHERE trx_state='LOCK WAIT')
                         + (SELECT COUNT(*) FROM performance_schema.data_lock_waits)
                    """, Integer.class);
            if (waiting != null && waiting > 0) {
                return;
            }
        }
        throw new AssertionError("没有观察到 InnoDB LOCK WAIT");
    }

    private void actAsAdmin() {
        actAs(adminId());
    }

    private void actAs(long userId) {
        jdbcTemplate.update("UPDATE sys_user SET status=0, password_change_required=0 WHERE id=?", userId);
        SecurityContextHolder.getContext().setAuthentication(new TokenAuthentication(
                new LoginUser(userId, null, Set.of("system:role:assign-menu"), Set.of("BOSS"), false)));
    }

    private long adminId() {
        return jdbcTemplate.queryForObject("SELECT id FROM sys_user WHERE username='admin' AND deleted_millis=0", Long.class);
    }

    private long employee(String name) {
        return userService.createUser(new UserCreateCommand(name + SEQUENCE.incrementAndGet(), "secret1", name,
                null, null, null, null, null, false, 0, null)).id();
    }

    private static String code() {
        return "QA_" + SEQUENCE.incrementAndGet();
    }

    private long employeeIn(String name, long deptId) {
        return userService.createUser(new UserCreateCommand(name + SEQUENCE.incrementAndGet(), "secret1", name,
                deptId, null, null, null, null, false, 0, null)).id();
    }

    private void grantPermissionThroughMenu(long roleId, String perms) {
        long menuId = nextId();
        jdbcTemplate.update("""
                INSERT INTO sys_menu (id, parent_id, name, type, perms, sort, status, creator, updater)
                VALUES (?, 0, ?, 3, ?, 0, 0, 0, 0)
                """, menuId, perms, perms);
        jdbcTemplate.update("INSERT INTO sys_role_menu (id, role_id, menu_id, creator, updater) VALUES (?, ?, ?, 0, 0)",
                nextId(), roleId, menuId);
    }

    /** 直接写入用户与角色的关联，绕过授权上限；授权上限由 userRoleAssignmentCannotExceedTheOperatorPermissions 单独验证。 */
    private void bindRole(long userId, long roleId) {
        jdbcTemplate.update("INSERT INTO sys_user_role (id, user_id, role_id, creator, updater) VALUES (?, ?, ?, 0, 0)",
                nextId(), userId, roleId);
    }

    private static long nextId() {
        return 9_100_000_000_000L + SEQUENCE.incrementAndGet();
    }

    private static LoginUser loginUser(long userId, Long deptId, String... permissions) {
        return new LoginUser(userId, deptId, Set.of(permissions), Set.of(), false);
    }

    private static void authenticate(LoginUser user) {
        SecurityContextHolder.getContext().setAuthentication(new TokenAuthentication(user));
    }

    private java.util.List<Long> activeMenus(long roleId) {
        return jdbcTemplate.queryForList(
                "SELECT menu_id FROM sys_role_menu WHERE role_id=? AND deleted_millis=0 ORDER BY menu_id", Long.class, roleId);
    }

    private java.util.List<Long> activeRoles(long userId) {
        return jdbcTemplate.queryForList(
                "SELECT role_id FROM sys_user_role WHERE user_id=? AND deleted_millis=0 ORDER BY role_id", Long.class, userId);
    }

    private static Throwable cause(Throwable error) {
        Throwable current = error;
        while (current instanceof ExecutionException && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }

    private static void assertCode(Throwable error, SystemErrorCodes code) {
        assertThat(cause(error)).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getErrorCode()).isEqualTo(code));
    }

    @FunctionalInterface
    private interface SchemaStep {
        void run(DataSource source, org.flywaydb.core.api.configuration.FluentConfiguration flyway) throws Exception;
    }
}
