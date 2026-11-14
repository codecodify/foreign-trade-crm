package com.codecodify.crm.core.composition.security;

import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.util.pattern.PathPattern;

import java.util.Set;

/**
 * 允许匿名访问的接口规则（包含 HTTP 方法与路径模式），
 * 由 MVC 路由解析得出，供安全过滤链放行和 Token 过滤器跳过认证共用。
 */
public record AnonymousEndpoint(Set<RequestMethod> methods, Set<PathPattern> patterns) {
    public AnonymousEndpoint {
        methods = Set.copyOf(methods);
        patterns = Set.copyOf(patterns);
    }
}
