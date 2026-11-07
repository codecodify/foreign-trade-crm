package com.codecodify.crm.core.modules.system.security;

import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Set;

/**
 * 待改密身份守卫：{@code password_change_required=true} 的登录身份只允许调用改密或登出，
 * 其他已登录接口（含权限查询、下拉、树）一律 403。在 Token 过滤器之后、请求授权之前生效；
 * 每次认证实时读取该状态，不依赖前端拦截。由 Composition 安全链装配。
 */
public final class InitialPasswordGuardFilter extends OncePerRequestFilter {

    private static final String UPDATE_PASSWORD = "/admin-api/system/user/update-password";
    private static final String LOGOUT = "/admin-api/system/auth/logout";
    private static final Set<AllowedRoute> ALLOWED = Set.of(
            new AllowedRoute("PUT", UPDATE_PASSWORD),
            new AllowedRoute("DELETE", LOGOUT));

    private final ObjectMapper objectMapper;

    public InitialPasswordGuardFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof TokenAuthentication tokenAuthentication) {
            LoginUser user = (LoginUser) tokenAuthentication.getPrincipal();
            if (user.passwordChangeRequired() && !isAllowed(request)) {
                SecurityErrorResponses.write(response, HttpServletResponse.SC_FORBIDDEN, "请先修改初始密码", objectMapper);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private static boolean isAllowed(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        String method = request.getMethod();
        return ALLOWED.contains(new AllowedRoute(method, path));
    }

    private record AllowedRoute(String method, String path) {
    }
}
