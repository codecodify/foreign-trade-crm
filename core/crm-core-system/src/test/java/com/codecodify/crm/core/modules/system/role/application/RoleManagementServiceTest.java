package com.codecodify.crm.core.modules.system.role.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.role.application.dto.AssignDataScopeCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.AssignMenuCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.CreateMenuCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.CreateRoleCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.EffectivePermissions;
import com.codecodify.crm.core.modules.system.role.application.dto.MenuRow;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleDetail;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleSnapshot;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleView;
import com.codecodify.crm.core.modules.system.role.application.dto.UpdateMenuCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.UpdateRoleCommand;
import com.codecodify.crm.core.modules.system.role.application.port.RoleAssignmentPort;
import com.codecodify.crm.core.modules.system.role.application.port.RoleQueryPort;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
import com.codecodify.crm.core.modules.system.user.application.dto.DeptFact;
import com.codecodify.crm.core.modules.system.user.application.port.UserDeptPort;
import com.codecodify.crm.testing.system.DirectSystemTransactions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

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
import static org.mockito.Mockito.inOrder;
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
    private final SystemWriteTransactions writeTransactions = DirectSystemTransactions.stub();
    private final UserDeptPort userDeptPort = mock(UserDeptPort.class);

    private RoleManagementService service;

    @BeforeEach
    void setUp() {
        when(operatorResolver.resolve()).thenReturn(1L);
        service = new RoleManagementService(queries, assignment, rolePermission, authorizer,
                operatorResolver, Clock.fixed(NOW, ZoneOffset.UTC), writeTransactions, userDeptPort);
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

    // ==================== Role Data Scope Tests ====================

    @Test
    void assignDataScopeCannotModifyBoss() {
        authorizerGrants("system:role:update");
        when(userDeptPort.lockDeptForUpdate(100L)).thenReturn(Optional.of(new DeptFact(100L, 0)));
        when(queries.lockRoleForUpdate(1L)).thenReturn(Optional.of(BOSS));

        assertThatThrownBy(() -> service.assignDataScope(new AssignDataScopeCommand(1L, 2, Set.of(100L))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_PRESET_PROTECTED));
        verify(assignment, never()).setRoleDepts(anyLong(), any(), any(), anyLong(), any());
        verify(assignment, never()).updateRoleDataScope(anyLong(), anyInt(), anyLong(), any());
    }

    @Test
    void assignDataScopeCustomDeptValidatesDeptExistence() {
        authorizerGrants("system:role:update");
        when(userDeptPort.lockDeptForUpdate(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.assignDataScope(new AssignDataScopeCommand(2L, 2, Set.of(999L))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_NOT_FOUND));
        verify(userDeptPort).lockDeptForUpdate(999L);
        verify(assignment, never()).setRoleDepts(anyLong(), any(), any(), anyLong(), any());
    }

    @Test
    void assignDataScopeCustomDeptWritesDiffAndUpdatesScope() {
        authorizerGrants("system:role:update");
        when(userDeptPort.lockDeptForUpdate(101L)).thenReturn(Optional.of(new DeptFact(101L, 0)));
        when(userDeptPort.lockDeptForUpdate(102L)).thenReturn(Optional.of(new DeptFact(102L, 0)));
        when(queries.lockRoleForUpdate(2L)).thenReturn(Optional.of(new RoleSnapshot(2L, "SALES", 5, 0)));
        when(queries.lockActiveDeptIds(2L)).thenReturn(Set.of(100L, 101L));

        service.assignDataScope(new AssignDataScopeCommand(2L, 2, Set.of(102L, 101L)));

        InOrder order = inOrder(userDeptPort, authorizer);
        order.verify(userDeptPort).lockDeptForUpdate(101L);
        order.verify(userDeptPort).lockDeptForUpdate(102L);
        order.verify(authorizer).lockBoss();
        verify(assignment).setRoleDepts(2L, Set.of(100L), Set.of(102L), 1L, NOW);
        verify(assignment).updateRoleDataScope(2L, 2, 1L, NOW);
    }

    @Test
    void assignDataScopeNonCustomCleansUpExistingDepts() {
        authorizerGrants("system:role:update");
        when(queries.lockRoleForUpdate(2L)).thenReturn(Optional.of(new RoleSnapshot(2L, "SALES", 2, 0)));

        service.assignDataScope(new AssignDataScopeCommand(2L, 3, Set.of()));

        verify(assignment).logicalDeleteRoleDepts(2L, 1L, NOW);
        verify(assignment).updateRoleDataScope(2L, 3, 1L, NOW);
    }

    @Test
    void deleteRoleCascadeDeletesRoleDepts() {
        authorizerGrants("system:role:delete");
        when(queries.lockRoleForUpdate(10L)).thenReturn(Optional.of(new RoleSnapshot(10L, "CUSTOM", 2, 0)));
        when(queries.hasActiveUserReferenceForUpdate(10L)).thenReturn(false);

        service.deleteRole(10L);

        verify(assignment).logicalDeleteRoleMenus(10L, 1L, NOW);
        verify(assignment).logicalDeleteRoleDepts(10L, 1L, NOW);
        verify(assignment).logicalDeleteRole(10L, 1L, NOW);
    }

    @Test
    void getRoleReturnsDeptIdsOnlyWhenCustomScope() {
        when(queries.findRoleView(10L)).thenReturn(Optional.of(new RoleView(10L, "CUSTOM", "自定义", 2, 1, 0, null)));
        when(queries.findGrantedMenuIds(10L)).thenReturn(Set.of(1L, 2L));
        when(queries.findRoleDeptIds(10L)).thenReturn(Set.of(100L, 200L));

        RoleDetail detail = service.getRole(10L);
        assertThat(detail.deptIds()).containsExactlyInAnyOrder(100L, 200L);

        when(queries.findRoleView(11L)).thenReturn(Optional.of(new RoleView(11L, "CUSTOM2", "自定义2", 1, 1, 0, null)));
        when(queries.findGrantedMenuIds(11L)).thenReturn(Set.of());

        RoleDetail detail2 = service.getRole(11L);
        assertThat(detail2.deptIds()).isEmpty();
    }

    // ==================== Menu CRUD Tests ====================

    @Test
    void createMenuOkForRoot() {
        authorizerGrants("system:menu:create");
        when(assignment.createMenu(0L, "客户管理", 1, null, "/customer", "team", 1, 0, 1L, NOW))
                .thenReturn(100L);

        long id = service.createMenu(new CreateMenuCommand(0L, "客户管理", 1, null, "/customer", "team", 1, 0));
        assertThat(id).isEqualTo(100L);
    }

    @Test
    void createMenuRejectsWhenParentNotFound() {
        authorizerGrants("system:menu:create");
        when(queries.lockMenuForUpdate(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createMenu(new CreateMenuCommand(999L, "子菜单", 2, "crm:sub:query", "/sub", null, 1, 0)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.MENU_PARENT_NOT_FOUND));
    }

    @Test
    void createMenuRejectsWhenParentIsButton() {
        authorizerGrants("system:menu:create");
        when(queries.lockMenuForUpdate(20L)).thenReturn(Optional.of(new MenuRow(20L, 16L, 3, "system:menu:delete", 0)));

        assertThatThrownBy(() -> service.createMenu(new CreateMenuCommand(20L, "子项", 2, "crm:sub:query", null, null, 1, 0)))
                .isInstanceOf(InvalidParameterException.class);
    }

    @Test
    void updateMenuRejectsWhenNotFound() {
        authorizerGrants("system:menu:update");
        when(queries.lockMenuForUpdate(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateMenu(new UpdateMenuCommand(999L, 0L, "更新菜单", 1, null, null, null, 1, 0)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.MENU_NOT_FOUND));
    }

    @Test
    void updateMenuRejectsCycleToSelf() {
        authorizerGrants("system:menu:update");
        when(queries.lockMenuForUpdate(100L)).thenReturn(Optional.of(new MenuRow(100L, 0L, 1, null, 0)));

        assertThatThrownBy(() -> service.updateMenu(new UpdateMenuCommand(100L, 100L, "自身循环", 1, null, null, null, 1, 0)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.MENU_PARENT_CYCLIC));
    }

    @Test
    void updateMenuRejectsCycleToDescendant() {
        authorizerGrants("system:menu:update");
        when(queries.lockMenuForUpdate(100L)).thenReturn(Optional.of(new MenuRow(100L, 0L, 1, null, 0)));
        when(queries.lockMenuForUpdate(102L)).thenReturn(Optional.of(new MenuRow(102L, 101L, 2, "crm:item:query", 0)));
        // 树结构: 100 -> 101 -> 102. 尝试把 100 的 parentId 改为 102
        when(queries.findAllMenuRows()).thenReturn(List.of(
                new MenuRow(100L, 0L, 1, null, 0),
                new MenuRow(101L, 100L, 1, null, 0),
                new MenuRow(102L, 101L, 2, "crm:item:query", 0)
        ));

        assertThatThrownBy(() -> service.updateMenu(new UpdateMenuCommand(100L, 102L, "更新", 1, null, null, null, 1, 0)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.MENU_PARENT_CYCLIC));
    }

    @Test
    void updateMenuRejectsConvertingParentWithChildrenToButton() {
        authorizerGrants("system:menu:update");
        when(queries.lockMenuForUpdate(100L)).thenReturn(Optional.of(new MenuRow(100L, 0L, 2, "crm:item:query", 0)));
        when(queries.hasActiveChildMenuForUpdate(100L)).thenReturn(true);

        assertThatThrownBy(() -> service.updateMenu(new UpdateMenuCommand(100L, 0L, "按钮", 3, "crm:item:create", null, null, 1, 0)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.MENU_HAS_CHILDREN));
        verify(assignment, never()).updateMenu(anyLong(), anyLong(), any(), anyInt(), any(), any(), any(), anyInt(), anyInt(), anyLong(), any());
    }

    @Test
    void updateMenuEnforcesBossMinPermissions() {
        authorizerGrants("system:menu:update");
        when(queries.lockMenuForUpdate(12L)).thenReturn(Optional.of(new MenuRow(12L, 11L, 2, "system:role:query", 0)));
        when(queries.lockMenuForUpdate(11L)).thenReturn(Optional.of(new MenuRow(11L, 0L, 1, null, 0)));
        when(queries.findAllMenuRows()).thenReturn(List.of(new MenuRow(11L, 0L, 1, null, 0), new MenuRow(12L, 11L, 2, "system:role:query", 0)));
        when(rolePermission.effectivePermissionsOfRole(1L)).thenReturn(Set.of("system:dept:query"));

        assertThatThrownBy(() -> service.updateMenu(new UpdateMenuCommand(12L, 11L, "停用角色菜单", 2, "system:role:query", "/role", null, 1, 1)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.BOSS_MIN_PERMISSION_REQUIRED));
    }

    @Test
    void deleteMenuProtectsPresetMenus() {
        authorizerGrants("system:menu:delete");
        when(queries.lockMenuForUpdate(20L)).thenReturn(Optional.of(new MenuRow(20L, 16L, 3, "system:menu:delete", 0)));

        assertThatThrownBy(() -> service.deleteMenu(20L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.MENU_PRESET_PROTECTED));
    }

    @Test
    void deleteMenuRejectsWhenHasActiveChildren() {
        authorizerGrants("system:menu:delete");
        when(queries.lockMenuForUpdate(100L)).thenReturn(Optional.of(new MenuRow(100L, 0L, 1, null, 0)));
        when(queries.hasActiveChildMenuForUpdate(100L)).thenReturn(true);

        assertThatThrownBy(() -> service.deleteMenu(100L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.MENU_HAS_CHILDREN));
        verify(assignment, never()).logicalDeleteMenu(anyLong(), anyLong(), any());
    }

    @Test
    void deleteMenuOkCascadesToRoleMenus() {
        authorizerGrants("system:menu:delete");
        when(queries.lockMenuForUpdate(100L)).thenReturn(Optional.of(new MenuRow(100L, 0L, 1, null, 0)));
        when(queries.hasActiveChildMenuForUpdate(100L)).thenReturn(false);

        service.deleteMenu(100L);

        verify(assignment).logicalDeleteRoleMenusByMenu(100L, 1L, NOW);
        verify(assignment).logicalDeleteMenu(100L, 1L, NOW);
    }
}
