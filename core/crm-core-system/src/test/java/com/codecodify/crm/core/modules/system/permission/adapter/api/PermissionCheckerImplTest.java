package com.codecodify.crm.core.modules.system.permission.adapter.api;

import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 功能权限校验测试：基于当前请求用户信息做纯内存判断，匿名、待改密、空参数均返回 false。 */
class PermissionCheckerImplTest {

    private final CurrentUserAccessor accessor = mock(CurrentUserAccessor.class);
    private final PermissionCheckerImpl checker = new PermissionCheckerImpl(accessor);

    @Test
    void permissionAndRoleChecksReadTheCurrentSnapshot() {
        when(accessor.getCurrentUser()).thenReturn(Optional.of(
                new LoginUser(7L, 100L, Set.of("system:user:create", "system:dept:query"),
                        Set.of("BOSS"), false)));
        assertThat(checker.hasPermission("system:user:create")).isTrue();
        assertThat(checker.hasPermission("system:user:delete")).isFalse();
        assertThat(checker.hasAnyPermissions("system:user:delete", "system:dept:query")).isTrue();
        assertThat(checker.hasAnyPermissions("x", "y")).isFalse();
        assertThat(checker.hasRole("BOSS")).isTrue();
        assertThat(checker.hasRole("SALES")).isFalse();
        assertThat(checker.hasAnyRoles("SALES", "BOSS")).isTrue();
    }

    @Test
    void anonymousIdentityNeverGrantsPermission() {
        when(accessor.getCurrentUser()).thenReturn(Optional.empty());
        assertThat(checker.hasPermission("system:user:create")).isFalse();
        assertThat(checker.hasAnyPermissions("system:user:create")).isFalse();
        assertThat(checker.hasRole("BOSS")).isFalse();
        assertThat(checker.hasAnyRoles("BOSS")).isFalse();
    }

    @Test
    void passwordChangeRequiredIdentityDoesNotGrantFunctionalPermission() {
        when(accessor.getCurrentUser()).thenReturn(Optional.of(
                new LoginUser(7L, null, Set.of("system:user:create"), Set.of("BOSS"), true)));
        assertThat(checker.hasPermission("system:user:create")).isFalse();
        assertThat(checker.hasRole("BOSS")).isFalse();
    }

    @Test
    void emptyVarargsReturnFalse() {
        when(accessor.getCurrentUser()).thenReturn(Optional.of(
                new LoginUser(7L, null, Set.of("system:user:create"), Set.of("BOSS"), false)));
        assertThat(checker.hasAnyPermissions()).isFalse();
        assertThat(checker.hasAnyRoles()).isFalse();
    }
}
