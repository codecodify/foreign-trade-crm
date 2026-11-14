package com.codecodify.crm.core.modules.system.security;

import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;

import java.util.Collection;
import java.util.List;

/**
 * Token 认证通过后写入 Spring Security 的身份对象。principal 为当前请求的
 * {@link LoginUser}；权限编码同时映射为 GrantedAuthority 供 hasAuthority 等场景兼容使用，
 * 业务接口授权统一通过 permission 表达式读取 {@link LoginUser}。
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
