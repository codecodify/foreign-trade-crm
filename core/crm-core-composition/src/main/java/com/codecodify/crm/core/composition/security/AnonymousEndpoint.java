package com.codecodify.crm.core.composition.security;

import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.util.pattern.PathPattern;

import java.util.Set;

/**
 * 匿名端点清单条目：由真实 MVC 映射派生，含 HTTP 方法与固定路径模式。
 * 供安全链放行与 Token 过滤器跳过认证复用同一份规则。
 */
public record AnonymousEndpoint(Set<RequestMethod> methods, Set<PathPattern> patterns) {
    public AnonymousEndpoint {
        methods = Set.copyOf(methods);
        patterns = Set.copyOf(patterns);
    }
}
