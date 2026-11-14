package com.codecodify.crm.core.modules.system.role.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.role.application.dto.AssignMenuCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.CreateRoleCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.EffectivePermissions;
import com.codecodify.crm.core.modules.system.role.application.dto.MenuRow;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleSnapshot;
import com.codecodify.crm.core.modules.system.role.application.dto.UpdateRoleCommand;
import com.codecodify.crm.core.modules.system.role.application.port.RoleAssignmentPort;
import com.codecodify.crm.core.modules.system.role.application.port.RoleQueryPort;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 角色管理与菜单分配用例：预设保护、授权上限、重新启用上限、BOSS 最低权限、集合并发与差异写。 */
class RoleManagementServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-07T00:00:00Z");
    private static final RoleSnapshot BOSS = new RoleSnapshot(1L, "BOSS", 1, 0);

    private final RoleQueryPort queries = mock(RoleQueryPort.class);
    private final RoleAssignmentPort assignment = mock(RoleAssignmentPort.class);
    private final RolePermissionService rolePermission = mock(RolePermissionService.class);
    private final RoleWriteAuthorizer authorizer = mock(RoleWriteAuthorizer.class);
    private final AuditOperatorResolver operatorResolver = mock(AuditOperatorResolver.class);
    private final SystemWriteTransactions writeTransactions = mock(SystemWriteTransactions.class);

    private RoleManagementService service;

    @BeforeEach
    void setUp() {
        when(writeTransactions.required(any())).thenAnswer(invocation ->
                invocation.getArgument(0, java.util.function.Supplier.class).get());
        when(operatorResolver.resolve()).thenReturn(1L);
        service = new RoleManagementService(queries, assignment, rolePermission, authorizer,
                operatorResolver, Clock.fixed(NOW, ZoneOffset.UTC), writeTransactions);
    }

    private void authorizerGrants(String... perms) {
        when(authorizer.lockBoss()).thenReturn(BOSS);
        when(authorizer.requireAuthorizedOperator(any()))
                .thenReturn(new EffectivePermissions(Set.of("BOSS"), Set.of(perms)));
    }

    @Test
    void createRoleChecksUniquenessAndInsertsWithCustomDataScope() {
        authorizerGrants("system:role:create");
        when(queries.existsActiveCode("SALES_LEAD")).thenReturn(false);
        when(assignment.createRole(any(), any(), anyInt(), anyInt(), anyInt(), any(), anyLong(), any())).thenReturn(77L);

        long id = service.createRole(new CreateRoleCommand("SALES_LEAD", "销售组长", 0, null));

        assertThat(id).isEqualTo(77L);
        verify(authorizer).lockBoss();
        verify(assignment).createRole("SALES_LEAD", "销售组长", 5, 0, 0, null, 1L, NOW);
    }

    @Test
    void createRoleRejectsDuplicateCode() {
        authorizerGrants("system:role:create");
        when(queries.existsActiveCode("BOSS")).thenReturn(true);
        assertThatThrownBy(() -> service.createRole(new CreateRoleCommand("BOSS", "x", 0, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_CODE_EXISTS));
        verify(assignment, never()).createRole(any(), any(), anyInt(), anyInt(), anyInt(), any(), anyLong(), any());
    }

    @Test
    void updateRoleCannotDisableBoss() {
        authorizerGrants("system:role:update", "system:role:query");
        when(queries.lockRoleForUpdate(1L)).thenReturn(Optional.of(BOSS));
        assertThatThrownBy(() -> service.updateRole(new UpdateRoleCommand(1L, "老板", 1, 1, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_PRESET_PROTECTED));
        verify(assignment, never()).updateRole(anyLong(), any(), anyInt(), anyInt(), any(), anyLong(), any());
    }

    @Test
    void updateRoleReEnableBeyondOperatorCeilingIsRejected() {
        authorizerGrants("system:role:update", "system:dept:query");
        when(queries.lockRoleForUpdate(50L)).thenReturn(Optional.of(new RoleSnapshot(50L, "CUSTOM", 5, 1)));
        when(rolePermission.effectivePermissionsOfRole(50L)).thenReturn(Set.of("system:user:create"));
        assertThatThrownBy(() -> service.updateRole(new UpdateRoleCommand(50L, "自定义", 0, 0, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_ASSIGN_INVALID));
        verify(assignment, never()).updateRole(anyLong(), any(), anyInt(), anyInt(), any(), anyLong(), any());
    }

    @Test
    void deleteRoleRejectsPresetAndReferenced() {
        authorizerGrants("system:role:delete");
        when(queries.lockRoleForUpdate(3L)).thenReturn(Optional.of(new RoleSnapshot(3L, "SALES", 5, 0)));
        assertThatThrownBy(() -> service.deleteRole(3L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_PRESET_PROTECTED));

        when(queries.lockRoleForUpdate(50L)).thenReturn(Optional.of(new RoleSnapshot(50L, "CUSTOM", 5, 0)));
        when(queries.hasActiveUserReferenceForUpdate(50L)).thenReturn(true);
        assertThatThrownBy(() -> service.deleteRole(50L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_REFERENCED_BY_USER));
        verify(assignment, never()).logicalDeleteRole(anyLong(), anyLong(), any());
    }

    @Test
    void deleteRoleOkDeletesMenusThenRole() {
        authorizerGrants("system:role:delete");
        when(queries.lockRoleForUpdate(50L)).thenReturn(Optional.of(new RoleSnapshot(50L, "CUSTOM", 5, 0)));

        service.deleteRole(50L);

        var order = org.mockito.Mockito.inOrder(assignment);
        order.verify(assignment).logicalDeleteRoleMenus(50L, 1L, NOW);
        order.verify(assignment).logicalDeleteRole(50L, 1L, NOW);
    }

    @Test
    void assignMenuWritesOnlyTheDiff() {
        authorizerGrants("system:role:assign-menu", "system:dept:query", "system:dept:create");
        when(queries.lockRoleForUpdate(50L)).thenReturn(Optional.of(new RoleSnapshot(50L, "CUSTOM", 5, 0)));
        when(queries.lockActiveMenuIds(50L)).thenReturn(List.of(7L, 9L));
        when(rolePermission.validateAssignableMenus(Set.of(8L)))
                .thenReturn(List.of(new MenuRow(8, 7, 3, "system:dept:create", 0)));

        service.assignMenu(new AssignMenuCommand(50L, Set.of(7L, 9L), Set.of(7L, 8L)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Set<Long>> remove = ArgumentCaptor.forClass(Set.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Set<Long>> add = ArgumentCaptor.forClass(Set.class);
        verify(assignment).setRoleMenus(org.mockito.ArgumentMatchers.eq(50L), remove.capture(), add.capture(),
                org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.eq(NOW));
        assertThat(remove.getValue()).containsExactly(9L);
        assertThat(add.getValue()).containsExactly(8L);
    }

    @Test
    void assignMenuNoOpWhenTargetEqualsCurrent() {
        authorizerGrants("system:role:assign-menu", "system:dept:query");
        when(queries.lockRoleForUpdate(50L)).thenReturn(Optional.of(new RoleSnapshot(50L, "CUSTOM", 5, 0)));
        when(queries.lockActiveMenuIds(50L)).thenReturn(List.of(7L));

        service.assignMenu(new AssignMenuCommand(50L, Set.of(7L), Set.of(7L)));

        verify(assignment, never()).setRoleMenus(anyLong(), any(), any(), anyLong(), any());
    }

    @Test
    void assignMenuConcurrentModificationWhenExpectedMismatch() {
        authorizerGrants("system:role:assign-menu", "system:dept:query");
        when(queries.lockRoleForUpdate(50L)).thenReturn(Optional.of(new RoleSnapshot(50L, "CUSTOM", 5, 0)));
        when(queries.lockActiveMenuIds(50L)).thenReturn(List.of(7L, 9L));

        assertThatThrownBy(() -> service.assignMenu(new AssignMenuCommand(50L, Set.of(7L), Set.of(7L, 8L))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.SYSTEM_CONCURRENT_MODIFICATION));
        verify(assignment, never()).setRoleMenus(anyLong(), any(), any(), anyLong(), any());
    }

    @Test
    void assignMenuRejectsBeyondOperatorCeiling() {
        authorizerGrants("system:role:assign-menu", "system:dept:query");
        when(queries.lockRoleForUpdate(50L)).thenReturn(Optional.of(new RoleSnapshot(50L, "CUSTOM", 5, 0)));
        when(queries.lockActiveMenuIds(50L)).thenReturn(List.of());
        when(rolePermission.validateAssignableMenus(Set.of(3L)))
                .thenReturn(List.of(new MenuRow(3, 2, 3, "system:user:create", 0)));
        assertThatThrownBy(() -> service.assignMenu(new AssignMenuCommand(50L, Set.of(), Set.of(3L))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_ASSIGN_INVALID));
    }

    @Test
    void assignMenuOnBossEnforcesMinimumPermissions() {
        authorizerGrants("system:role:assign-menu", "system:dept:query");
        when(queries.lockRoleForUpdate(1L)).thenReturn(Optional.of(BOSS));
        when(queries.lockActiveMenuIds(1L)).thenReturn(List.of(2L));
        when(rolePermission.validateAssignableMenus(Set.of(7L)))
                .thenReturn(List.of(new MenuRow(7, 1, 2, "system:dept:query", 0)));
        when(rolePermission.effectivePermissionsOfMenus(Set.of(7L))).thenReturn(Set.of("system:dept:query"));

        assertThatThrownBy(() -> service.assignMenu(new AssignMenuCommand(1L, Set.of(2L), Set.of(7L))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.BOSS_MIN_PERMISSION_REQUIRED));
    }
}
