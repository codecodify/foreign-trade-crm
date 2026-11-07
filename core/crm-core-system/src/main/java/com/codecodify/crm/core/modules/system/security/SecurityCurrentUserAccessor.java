package com.codecodify.crm.core.modules.system.security;

import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 适配 Spring Security 的当前身份读取：只认 {@link TokenAuthentication} 承载的
 * {@link LoginUser}，框架匿名身份或其他 Authentication 均视为未登录，
 * 不把 {@code isAuthenticated()} 当作真实 CRM 身份判据。
 */
@Component
public class SecurityCurrentUserAccessor implements CurrentUserAccessor {

    @Override
    public Optional<LoginUser> getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof TokenAuthentication tokenAuthentication) {
            return Optional.of((LoginUser) tokenAuthentication.getPrincipal());
        }
        return Optional.empty();
    }

    @Override
    public LoginUser requireLogin() {
        return getCurrentUser().orElseThrow(() -> new IllegalStateException("当前请求没有真实登录身份"));
    }
}
