package com.codecodify.crm.core.modules.system.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

/**
 * 拒绝访问处理器：已登录但无权限时返回 403 与统一 {code, message} 错误体，不冒充会话过期。
 * 由 Composition 安全链装配。
 */
public final class JsonAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    public JsonAccessDeniedHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        SecurityErrorResponses.write(response, HttpServletResponse.SC_FORBIDDEN, "无权限访问", objectMapper);
    }
}
