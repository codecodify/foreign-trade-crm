package com.codecodify.crm.core.modules.system.role.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.auth.application.port.InitialAdminGuard;
import com.codecodify.crm.core.modules.system.role.application.dto.AssignUserRoleCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.EffectivePermissions;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleSnapshot;
import com.codecodify.crm.core.modules.system.role.application.port.RoleAssignmentPort;
import com.codecodify.crm.core.modules.system.role.application.port.RoleQueryPort;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCredential;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 用户角色分配用例：禁止新增 BOSS、初始管理员保护、授权上限、禁用目标、集合并发与差异写。 */
class UserRoleServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-07T00:00:00Z");
    private static final RoleSnapshot BOSS = new RoleSnapshot(1L, "BOSS", 1, 0);

    private final RoleQueryPort queries = mock(RoleQueryPort.class);
    private final RoleAssignmentPort assignment = mock(RoleAssignmentPort.class);
    private final RolePermissionService rolePermission = mock(RolePermissionService.class);
    private final RoleWriteAuthorizer authorizer = mock(RoleWriteAuthorizer.class);
    private final UserQueryPort userQueries = mock(UserQueryPort.class);
    private final InitialAdminGuard initialAdminGuard = mock(InitialAdminGuard.class);
    private final AuditOperatorResolver operatorResolver = mock(AuditOperatorResolver.class);
    private final SystemWriteTransactions writeTransactions = mock(SystemWriteTransactions.class);

    private UserRoleService service;

    @BeforeEach
    void setUp() {
        when(writeTransactions.required(any())).thenAnswer(invocation ->
                invocation.getArgument(0, java.util.function.Supplier.class).get());
        when(operatorResolver.resolve()).thenReturn(1L);
        service = new UserRoleService(queries, assignment, rolePermission, authorizer, userQueries,
                initialAdminGuard, operatorResolver, Clock.fixed(NOW, ZoneOffset.UTC), writeTransactions);
    }

    private void authorizerGrants(String... perms) {
        when(authorizer.lockBoss()).thenReturn(BOSS);
        when(authorizer.requireAuthorizedOperator(any()))
                .thenReturn(new EffectivePermissions(Set.of("BOSS"), Set.of(perms)));
        when(userQueries.lockCredentialById(1L)).thenReturn(Optional.of(operator()));
    }

    private static UserCredential operator() {
        return new UserCredential(1L, "hash", 0, null, false);
    }

    private void targetUserEnabled() {
        when(userQueries.lockCredentialById(42L)).thenReturn(Optional.of(new UserCredential(42L, "h", 0, 100L, false)));
    }

    @Test
    void assignUserRoleWritesOnlyTheAddedRole() {
        authorizerGrants("system:permission:assign-user-role", "system:dept:query");
        targetUserEnabled();
        when(queries.lockRolesForUpdate(Set.of(3L, 4L)))
                .thenReturn(List.of(new RoleSnapshot(4L, "MERCHANDISER", 5, 0)));
        when(queries.lockActiveUserRoleIds(42L)).thenReturn(List.of(3L));
        when(rolePermission.effectivePermissionsOfRole(4L)).thenReturn(Set.of("system:dept:query"));

        service.assignUserRole(new AssignUserRoleCommand(42L, Set.of(3L), Set.of(3L, 4L)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Set<Long>> add = ArgumentCaptor.forClass(Set.class);
        verify(assignment).setUserRoles(eq(42L), org.mockito.ArgumentMatchers.anySet(), add.capture(),
                eq(1L), eq(NOW));
        assertThat(add.getValue()).containsExactly(4L);
        verify(queries, never()).findExistingEnabledRoleIds(any());
    }

    @Test
    void assignUserRoleCannotAddBossBinding() {
        authorizerGrants("system:permission:assign-user-role", "system:dept:query");
        targetUserEnabled();
        when(queries.lockRolesForUpdate(Set.of(1L))).thenReturn(List.of(BOSS));
        when(queries.lockActiveUserRoleIds(42L)).thenReturn(List.of());

        assertThatThrownBy(() -> service.assignUserRole(new AssignUserRoleCommand(42L, Set.of(), Set.of(1L))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_BOSS_ASSIGN_FORBIDDEN));
        verify(assignment, never()).setUserRoles(anyLong(), any(), any(), anyLong(), any());
    }

    @Test
    void assignUserRoleCannotRemoveInitialAdminBoss() {
        authorizerGrants("system:permission:assign-user-role", "system:dept:query");
        targetUserEnabled();
        when(initialAdminGuard.isInitialAdmin(42L)).thenReturn(true);
        when(queries.lockRolesForUpdate(Set.of(1L))).thenReturn(List.of(BOSS));
        when(queries.lockActiveUserRoleIds(42L)).thenReturn(List.of(1L));

        assertThatThrownBy(() -> service.assignUserRole(new AssignUserRoleCommand(42L, Set.of(1L), Set.of())))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.INITIAL_ADMIN_PROTECTED));
    }

    @Test
    void assignUserRoleRejectsDisabledRoleTarget() {
        authorizerGrants("system:permission:assign-user-role", "system:dept:query");
        targetUserEnabled();
        when(queries.lockRolesForUpdate(Set.of(2L)))
                .thenReturn(List.of(new RoleSnapshot(2L, "SALES_MANAGER", 4, 1)));
        when(queries.lockActiveUserRoleIds(42L)).thenReturn(List.of());

        assertThatThrownBy(() -> service.assignUserRole(new AssignUserRoleCommand(42L, Set.of(), Set.of(2L))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_ASSIGN_INVALID));
    }

    @Test
    void assignUserRoleRejectsBeyondOperatorCeiling() {
        authorizerGrants("system:permission:assign-user-role", "system:dept:query");
        targetUserEnabled();
        when(queries.lockRolesForUpdate(Set.of(9L)))
                .thenReturn(List.of(new RoleSnapshot(9L, "CUSTOM", 5, 0)));
        when(queries.lockActiveUserRoleIds(42L)).thenReturn(List.of());
        when(rolePermission.effectivePermissionsOfRole(9L)).thenReturn(Set.of("system:user:create"));

        assertThatThrownBy(() -> service.assignUserRole(new AssignUserRoleCommand(42L, Set.of(), Set.of(9L))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_ASSIGN_INVALID));
    }

    @Test
    void assignUserRoleRejectsDisabledTargetUserWhenAddingRoles() {
        authorizerGrants("system:permission:assign-user-role", "system:dept:query");
        when(userQueries.lockCredentialById(42L)).thenReturn(Optional.of(new UserCredential(42L, "h", 1, 100L, false)));
        when(queries.lockActiveUserRoleIds(42L)).thenReturn(List.of());

        assertThatThrownBy(() -> service.assignUserRole(new AssignUserRoleCommand(42L, Set.of(), Set.of(4L))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_DISABLED));
    }

    @Test
    void assignUserRoleConcurrentModificationWhenExpectedMismatch() {
        authorizerGrants("system:permission:assign-user-role", "system:dept:query");
        targetUserEnabled();
        when(queries.lockActiveUserRoleIds(42L)).thenReturn(List.of(3L, 5L));

        assertThatThrownBy(() -> service.assignUserRole(new AssignUserRoleCommand(42L, Set.of(3L), Set.of(3L, 4L))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.SYSTEM_CONCURRENT_MODIFICATION));
    }

    @Test
    void listUserRolesRejectsMissingUser() {
        when(userQueries.getUser(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.listUserRoles(999L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_NOT_FOUND));
    }
}
