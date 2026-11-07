package com.codecodify.crm.core.modules.system.security;

import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;

import java.util.Collection;
import java.util.List;

/**
 * 不透明 Token 认证后建立的 Spring Security 身份。principal 为本次请求的
 * {@link LoginUser} 快照（公开契约，不暴露框架类型）；权限串同时映射为 GrantedAuthority，
 * 供潜在的 hasAuthority 场景使用，但功能授权统一走 permission 表达式读取快照。
 */
public final class TokenAuthentication implements Authentication {

    private final LoginUser principal;
    private final List<GrantedAuthority> authorities;

    public TokenAuthentication(LoginUser principal) {
        this.principal = principal;
        this.authorities = AuthorityUtils.createAuthorityList(
                principal.permissions().toArray(new String[0]));
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public Object getCredentials() {
        return null;
    }

    @Override
    public Object getDetails() {
        return null;
    }

    @Override
    public Object getPrincipal() {
        return principal;
    }

    @Override
    public boolean isAuthenticated() {
        return true;
    }

    @Override
    public void setAuthenticated(boolean isAuthenticated) {
        // 令牌身份始终已认证，不接受外部改写。
    }

    @Override
    public String getName() {
        return Long.toString(principal.id());
    }
}
