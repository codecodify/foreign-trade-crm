package com.codecodify.crm.core.modules.system.security;

import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.auth.application.AuthApplicationService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.dao.DataAccessException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.transaction.TransactionException;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Optional;

/**
 * 不透明 Bearer Token 认证过滤器：基于 {@link OncePerRequestFilter}，每个请求只执行一次。
 * 匿名登记匹配的请求跳过旧 Token 认证（含登录携带无效/过期 Bearer）；否则校验 Token、
 * 用户状态与最新权限，构造 {@link TokenAuthentication} 写入 SecurityContext，请求结束清理。
 * 令牌无效/过期/账号禁用返回 401；数据库等服务故障返回 503，不伪装成凭据错误。
 * 由 Composition 安全链装配（非 Servlet 自动注册），保证只在安全链执行一次。
 */
public final class TokenAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthApplicationService authService;
    private final RequestMatcher publicEndpoints;
    private final AuthenticationEntryPoint entryPoint;
    private final ObjectMapper objectMapper;

    public TokenAuthenticationFilter(AuthApplicationService authService, RequestMatcher publicEndpoints,
                                     AuthenticationEntryPoint entryPoint, ObjectMapper objectMapper) {
        this.authService = authService;
        this.publicEndpoints = publicEndpoints;
        this.entryPoint = entryPoint;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (publicEndpoints.matches(request)) {
            chain.doFilter(request, response);
            return;
        }
        String token = resolveBearer(request);
        if (token == null) {
            chain.doFilter(request, response);
            return;
        }
        Optional<LoginUser> user;
        try {
            user = authService.authenticate(token);
        } catch (DataAccessException | TransactionException serviceFault) {
            SecurityContextHolder.clearContext();
            SecurityErrorResponses.write(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "服务暂不可用", objectMapper);
            return;
        }
        if (user.isEmpty()) {
            SecurityContextHolder.clearContext();
            entryPoint.commence(request, response, new InsufficientAuthenticationException("无效或已过期的令牌"));
            return;
        }
        SecurityContextHolder.getContext().setAuthentication(new TokenAuthentication(user.get()));
        try {
            chain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private static String resolveBearer(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith(BEARER_PREFIX)) {
            String token = authorization.substring(BEARER_PREFIX.length()).trim();
            return token.isEmpty() ? null : token;
        }
        return null;
    }
}
