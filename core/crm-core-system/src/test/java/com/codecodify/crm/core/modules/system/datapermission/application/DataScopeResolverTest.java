package com.codecodify.crm.core.modules.system.datapermission.application;

import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.datapermission.application.dto.ResolvedDataScope;
import com.codecodify.crm.core.modules.system.role.application.RolePermissionService;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleScopeGrant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 数据范围解析测试：覆盖 5 种范围、跨操作权限隔离、无部门账号与停用部门边界。 */
class DataScopeResolverTest {

    private final RolePermissionService rolePermissionService = mock(RolePermissionService.class);
    private final DeptApi deptApi = mock(DeptApi.class);
    private DataScopeResolver resolver;

    @BeforeEach
    void setUp() {
        resolver = new DataScopeResolver(rolePermissionService, deptApi);
    }

    @Test
    void returnsDeniedWhenUnauthenticatedPendingPasswordOrMissingPermission() {
        LoginUser pendingUser = new LoginUser(10L, 100L, Set.of("crm:customer:query"), Set.of("SALES"), true);
        LoginUser normalUser = new LoginUser(10L, 100L, Set.of("crm:customer:query"), Set.of("SALES"), false);

        assertThat(resolver.resolve(null, "crm:customer:query").permitted()).isFalse();
        assertThat(resolver.resolve(pendingUser, "crm:customer:query").permitted()).isFalse();
        assertThat(resolver.resolve(normalUser, "crm:customer:update").permitted()).isFalse();
        verifyNoInteractions(rolePermissionService, deptApi);
    }

    @Test
    void isolatesScopesByRequestedPermissionEvenWithWideReadRole() {
        LoginUser user = new LoginUser(10L, 100L,
                Set.of("crm:customer:query", "crm:customer:update"),
                Set.of("FINANCE", "SALES"), false);
        when(rolePermissionService.findEffectiveRolesGranting(10L, "crm:customer:query"))
                .thenReturn(List.of(new RoleScopeGrant(1L, "FINANCE", 1), new RoleScopeGrant(2L, "SALES", 5)));
        when(rolePermissionService.findEffectiveRolesGranting(10L, "crm:customer:update"))
                .thenReturn(List.of(new RoleScopeGrant(2L, "SALES", 5)));

        ResolvedDataScope readScope = resolver.resolve(user, "crm:customer:query");
        ResolvedDataScope writeScope = resolver.resolve(user, "crm:customer:update");

        assertThat(readScope.permitted()).isTrue();
        assertThat(readScope.allAccess()).isTrue();
        assertThat(writeScope.permitted()).isTrue();
        assertThat(writeScope.allAccess()).isFalse();
        assertThat(writeScope.deptIds()).isEmpty();
        assertThat(writeScope.currentUserId()).isEqualTo(10L);
    }

    @Test
    void mergesCustomDeptDeptOnlyAndDeptAndChildCorrectly() {
        LoginUser user = new LoginUser(20L, 100L, Set.of("crm:order:query"), Set.of("MIX"), false);
        when(rolePermissionService.findEffectiveRolesGranting(20L, "crm:order:query"))
                .thenReturn(List.of(
                        new RoleScopeGrant(2L, "R_CUSTOM", 2),
                        new RoleScopeGrant(3L, "R_DEPT", 3),
                        new RoleScopeGrant(4L, "R_CHILD", 4)));
        // 历史自定义范围保留非删除的停用部门 301
        when(rolePermissionService.findRoleDeptIds(Set.of(2L))).thenReturn(Set.of(301L, 302L));
        when(deptApi.getDepts(Set.of(301L, 302L))).thenReturn(List.of(
                new DeptDto(301L, 0L, "历史撤并部门", null, 1)));
        when(deptApi.getDept(100L)).thenReturn(Optional.of(new DeptDto(100L, 0L, "一部", null, 0)));
        when(deptApi.getChildDeptIds(100L)).thenReturn(Set.of(100L, 101L, 102L));

        ResolvedDataScope scope = resolver.resolve(user, "crm:order:query");
        assertThat(scope.allAccess()).isFalse();
        assertThat(scope.deptIds()).containsExactlyInAnyOrder(301L, 100L, 101L, 102L);
    }

    @Test
    void deptOnlySkipsDisabledOwnDeptAndNullDeptUserNeverExpands() {
        LoginUser noDeptUser = new LoginUser(30L, null, Set.of("crm:lead:query"), Set.of("SALES"), false);
        when(rolePermissionService.findEffectiveRolesGranting(30L, "crm:lead:query"))
                .thenReturn(List.of(new RoleScopeGrant(3L, "R_DEPT", 3), new RoleScopeGrant(4L, "R_CHILD", 4)));

        ResolvedDataScope noDeptScope = resolver.resolve(noDeptUser, "crm:lead:query");
        assertThat(noDeptScope.permitted()).isTrue();
        assertThat(noDeptScope.allAccess()).isFalse();
        assertThat(noDeptScope.deptIds()).isEmpty();

        LoginUser disabledDeptUser = new LoginUser(31L, 500L, Set.of("crm:lead:query"), Set.of("R_DEPT"), false);
        when(rolePermissionService.findEffectiveRolesGranting(31L, "crm:lead:query"))
                .thenReturn(List.of(new RoleScopeGrant(3L, "R_DEPT", 3)));
        when(deptApi.getDept(500L)).thenReturn(Optional.of(new DeptDto(500L, 0L, "已停用", null, 1)));

        ResolvedDataScope disabledDeptScope = resolver.resolve(disabledDeptUser, "crm:lead:query");
        assertThat(disabledDeptScope.deptIds()).isEmpty();
    }

    @Test
    void rejectsUnknownDataScopeValue() {
        LoginUser user = new LoginUser(40L, 100L, Set.of("crm:lead:query"), Set.of("BAD"), false);
        when(rolePermissionService.findEffectiveRolesGranting(40L, "crm:lead:query"))
                .thenReturn(List.of(new RoleScopeGrant(9L, "BAD", 99)));

        assertThatThrownBy(() -> resolver.resolve(user, "crm:lead:query"))
                .isInstanceOf(IllegalStateException.class);
    }
}
