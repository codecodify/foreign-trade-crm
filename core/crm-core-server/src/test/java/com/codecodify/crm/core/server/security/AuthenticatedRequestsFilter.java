package com.codecodify.crm.core.server.security;

import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.security.TokenAuthentication;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.util.Set;

/**
 * 测试专用过滤器：为请求设置指定的登录身份（默认拥有全部 System 权限且非待改密状态），
 * 使受保护接口可通过方法安全鉴权直接到达 Controller，或用于验证 403；请求结束后清理上下文，避免线程复用串号。
 * 仅存在于 Server 测试代码中，不会打包进生产制品。
 */
public final class AuthenticatedRequestsFilter implements Filter {

    /** 覆盖现有 System 端点权限串，供错误体回归越过 @PreAuthorize。 */
    static final LoginUser FULL_ACCESS = new LoginUser(1L, 100L, Set.of(
            "system:user:create", "system:user:update", "system:user:delete", "system:user:query",
            "system:user:delete-token", "system:dept:create", "system:dept:update", "system:dept:delete",
            "system:dept:query"), Set.of("BOSS"), false);

    private final LoginUser user;

    public AuthenticatedRequestsFilter() {
        this(FULL_ACCESS);
    }

    public AuthenticatedRequestsFilter(LoginUser user) {
        this.user = user;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        SecurityContextHolder.getContext().setAuthentication(new TokenAuthentication(user));
        try {
            chain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
