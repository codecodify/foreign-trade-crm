package com.codecodify.crm.core.modules.system.datapermission.adapter.api;

import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.datapermission.BizMemberDto;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.datapermission.application.BizMemberService;
import com.codecodify.crm.core.modules.system.datapermission.application.DataScopeResolver;
import com.codecodify.crm.core.modules.system.datapermission.application.SystemExecutionContext;
import com.codecodify.crm.core.modules.system.datapermission.application.dto.BizMemberItem;
import com.codecodify.crm.core.modules.system.datapermission.application.dto.ResolvedDataScope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** DataPermissionApi 单条记录读写裁决与我的协作级别查询测试。 */
class DataPermissionApiImplTest {

    private final CurrentUserAccessor currentUserAccessor = mock(CurrentUserAccessor.class);
    private final DataScopeResolver dataScopeResolver = mock(DataScopeResolver.class);
    private final BizMemberService bizMemberService = mock(BizMemberService.class);
    private DataPermissionApiImpl api;

    @BeforeEach
    void setUp() {
        api = new DataPermissionApiImpl(currentUserAccessor, dataScopeResolver, bizMemberService);
    }

    @Test
    void enforcesFunctionalPermissionBeforeMemberCollaboration() {
        LoginUser user = new LoginUser(10L, 100L, Set.of(), Set.of("SALES"), false);
        when(currentUserAccessor.getCurrentUser()).thenReturn(Optional.of(user));
        when(dataScopeResolver.resolve(user, "crm:customer:query")).thenReturn(ResolvedDataScope.denied(10L));

        ResourcePermissionContext ctx = new ResourcePermissionContext("customer", 1000L, 20L, 200L);
        assertThatThrownBy(() -> api.checkReadPermission(ctx, "crm:customer:query"))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(bizMemberService);
    }

    @Test
    void readOnlyMemberCanReadButCannotWriteAndOwnerOrDeptMatchIsAllowed() {
        LoginUser user = new LoginUser(10L, 100L,
                Set.of("crm:customer:query", "crm:customer:update"), Set.of("SALES"), false);
        when(currentUserAccessor.getCurrentUser()).thenReturn(Optional.of(user));
        when(dataScopeResolver.resolve(user, "crm:customer:query"))
                .thenReturn(new ResolvedDataScope(true, false, Set.of(100L), 10L));
        when(dataScopeResolver.resolve(user, "crm:customer:update"))
                .thenReturn(new ResolvedDataScope(true, false, Set.of(100L), 10L));

        ResourcePermissionContext otherDeptResource = new ResourcePermissionContext("customer", 1000L, 20L, 200L);
        when(bizMemberService.findPermissionLevel("customer", 1000L, 10L))
                .thenReturn(Optional.of(BizMemberDto.READ_ONLY));

        assertThatNoException().isThrownBy(() -> api.checkReadPermission(otherDeptResource, "crm:customer:query"));
        assertThatThrownBy(() -> api.checkWritePermission(otherDeptResource, "crm:customer:update"))
                .isInstanceOf(AccessDeniedException.class);

        ResourcePermissionContext sameDeptResource = new ResourcePermissionContext("customer", 1001L, 20L, 100L);
        assertThatNoException().isThrownBy(() -> api.checkWritePermission(sameDeptResource, "crm:customer:update"));
    }

    @Test
    void returnsMyPermissionLevelAndAllowsScopedSystemBypass() {
        when(currentUserAccessor.getCurrentUser()).thenReturn(Optional.empty());
        ResourcePermissionContext ctx = new ResourcePermissionContext("customer", 55L, 20L, 100L);

        assertThat(api.getMyPermissionLevel(ctx)).isNull();
        assertThatThrownBy(() -> api.checkReadPermission(ctx, "crm:customer:query"))
                .isInstanceOf(AccessDeniedException.class);

        SystemExecutionContext.runWithBypass(Set.of("customer"),
                () -> assertThatNoException().isThrownBy(() -> api.checkWritePermission(ctx, "crm:customer:update")));

        LoginUser user = new LoginUser(20L, 100L, Set.of(), Set.of(), false);
        when(currentUserAccessor.getCurrentUser()).thenReturn(Optional.of(user));
        assertThat(api.getMyPermissionLevel(ctx)).isEqualTo(0);

        ResourcePermissionContext shared = new ResourcePermissionContext("customer", 55L, 99L, 100L);
        when(bizMemberService.findPermissionLevel("customer", 55L, 20L)).thenReturn(Optional.of(20));
        assertThat(api.getMyPermissionLevel(shared)).isEqualTo(20);

        when(bizMemberService.getMembers("customer", 55L)).thenReturn(List.of(new BizMemberItem(20L, 20)));
        assertThat(api.getMembers("customer", 55L)).containsExactly(new BizMemberDto(20L, 20));
    }
}
