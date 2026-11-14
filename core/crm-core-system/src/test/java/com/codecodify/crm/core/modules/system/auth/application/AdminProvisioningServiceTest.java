package com.codecodify.crm.core.modules.system.auth.application;

import com.codecodify.crm.core.modules.system.role.application.RolePermissionService;
import com.codecodify.crm.core.modules.system.user.application.UserApplicationService;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCredential;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import com.codecodify.crm.testing.system.DirectSystemTransactions;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AdminProvisioningServiceTest {
    private final UserApplicationService users = mock(UserApplicationService.class);
    private final UserQueryPort queries = mock(UserQueryPort.class);
    private final RolePermissionService roles = mock(RolePermissionService.class);

    @Test
    void rejectsAnExistingOrdinaryAdminWithoutGrantingBoss() {
        when(queries.findActiveIdByUsername("admin")).thenReturn(Optional.of(73L));
        when(queries.lockCredentialById(73L)).thenReturn(Optional.of(credential()));
        when(roles.getEnabledRoleCodes(73L)).thenReturn(Set.of("SALES"));

        assertThatThrownBy(() -> provisioner().afterSingletonsInstantiated())
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("管理员初始化冲突");
        verifyNoInteractions(users);
        verify(roles, never()).bindRoleByCode(anyLong(), anyString(), anyLong(), any());
    }

    @Test
    void restartWithAnExistingBossDoesNotRewriteTheAccountOrGrant() {
        when(queries.findActiveIdByUsername("admin")).thenReturn(Optional.of(73L));
        when(queries.lockCredentialById(73L)).thenReturn(Optional.of(credential()));
        when(roles.getEnabledRoleCodes(73L)).thenReturn(Set.of("BOSS"));

        provisioner().afterSingletonsInstantiated();

        verifyNoInteractions(users);
        verify(roles, never()).bindRoleByCode(anyLong(), anyString(), anyLong(), any());
    }

    private static UserCredential credential() {
        return new UserCredential(73L, "hash", 0, null, true);
    }

    private AdminProvisioningService provisioner() {
        var properties = new SecurityProperties();
        properties.setAdminInitialPassword("fixture-password");
        when(queries.lockCredentialById(anyLong()))
                .thenReturn(Optional.of(new UserCredential(73L, "hash", 0, null, true)));
        return new AdminProvisioningService(properties, users, queries, roles, Clock.systemUTC(),
                DirectSystemTransactions.stub());
    }
}
