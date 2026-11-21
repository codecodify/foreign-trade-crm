package com.codecodify.crm.core.composition.security;

import com.codecodify.crm.core.modules.system.sensitive.application.MaskingContextHolder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** 在每个 HTTP 请求结束（含异常路径）时清理脱敏输出模式上下文，防止线程复用串用权限模式。 */
public class MaskingContextCleanupFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            filterChain.doFilter(request, response);
        } finally {
            MaskingContextHolder.clear();
        }
    }
}
