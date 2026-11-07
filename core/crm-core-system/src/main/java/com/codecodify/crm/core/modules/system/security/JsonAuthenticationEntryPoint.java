package com.codecodify.crm.core.modules.system.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

/**
 * 未认证入口点：返回 401、{@code WWW-Authenticate: Bearer} 挑战与统一 {code, message} 错误体，
 * 不跳转 HTML 登录页。由 Composition 安全链装配。
 */
public final class JsonAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    public JsonAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        response.setHeader("WWW-Authenticate", "Bearer");
        SecurityErrorResponses.write(response, HttpServletResponse.SC_UNAUTHORIZED, "未认证或会话已失效", objectMapper);
    }
}
