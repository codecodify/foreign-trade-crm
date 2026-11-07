package com.codecodify.crm.core.modules.system.security;

import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SecurityCurrentUserAccessorTest {

    private final SecurityCurrentUserAccessor accessor = new SecurityCurrentUserAccessor();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void readsLoginUserFromTokenAuthentication() {
        LoginUser user = new LoginUser(9L, 100L, Set.of("system:dept:query"), Set.of("BOSS"), false);
        SecurityContextHolder.getContext().setAuthentication(new TokenAuthentication(user));
        assertThat(accessor.getCurrentUser()).containsSame(user);
        assertThat(accessor.requireLogin()).isSameAs(user);
    }

    @Test
    void treatsFrameworkAnonymousOrOtherAuthenticationAsNotLoggedIn() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("anonymous", null, AuthorityUtils.NO_AUTHORITIES));
        assertThat(accessor.getCurrentUser()).isEmpty();
        assertThatThrownBy(accessor::requireLogin).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void emptyContextIsNotLoggedIn() {
        SecurityContextHolder.clearContext();
        assertThat(accessor.getCurrentUser()).isEmpty();
    }

    @Test
    void expressionBeanDelegatesToPermissionChecker() {
        PermissionChecker checker = mock(PermissionChecker.class);
        when(checker.hasPermission("system:user:create")).thenReturn(true);
        when(checker.hasAnyRoles("BOSS")).thenReturn(true);
        PermissionExpression expression = new PermissionExpression(checker);
        assertThat(expression.hasPermission("system:user:create")).isTrue();
        assertThat(expression.hasAnyRoles("BOSS")).isTrue();
        verify(checker).hasPermission("system:user:create");
    }

    @Test
    void tokenAuthenticationExposesLoginUserPrincipalAndPermissionsAsAuthorities() {
        LoginUser user = new LoginUser(3L, null, Set.of("system:dept:query"), Set.of("BOSS"), false);
        Authentication authentication = new TokenAuthentication(user);
        assertThat(authentication.getPrincipal()).isSameAs(user);
        assertThat(authentication.getName()).isEqualTo("3");
        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getAuthorities())
                .extracting("authority").containsExactly("system:dept:query");
    }
}
