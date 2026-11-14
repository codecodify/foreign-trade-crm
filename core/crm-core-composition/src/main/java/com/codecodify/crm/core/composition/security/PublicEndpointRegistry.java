package com.codecodify.crm.core.composition.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;

import java.util.List;

/**
 * 匿名接口注册器：在 MVC 路由初始化完成后校验并生成不可变匿名规则。
 * 校验失败直接阻断启动；审核完成前 matches 恒返回 false，不以默认放行兜底。
 * 同时作为 Spring Security 的 RequestMatcher，供安全过滤链和 Token 过滤器共用。
 */
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class PublicEndpointRegistry implements SmartInitializingSingleton,
        org.springframework.security.web.util.matcher.RequestMatcher {

    private final RequestMappingHandlerMapping handlerMapping;
    private final EndpointAuthorizationAudit audit;
    private volatile List<AnonymousEndpoint> matchers = List.of();

    public PublicEndpointRegistry(RequestMappingHandlerMapping handlerMapping, EndpointAuthorizationAudit audit) {
        this.handlerMapping = handlerMapping;
        this.audit = audit;
    }

    /** MVC 注册全部 HandlerMethod 后执行发现与审核，通过后发布不可变匹配规则。 */
    @Override
    public void afterSingletonsInstantiated() {
        this.matchers = audit.audit(audit.handlerMethodsOf(handlerMapping));
    }

    @Override
    public boolean matches(HttpServletRequest request) {
        List<AnonymousEndpoint> current = matchers;
        if (current.isEmpty()) {
            return false;
        }
        String method = request.getMethod();
        var path = ServletRequestPathUtils.parse(request).pathWithinApplication();
        for (AnonymousEndpoint matcher : current) {
            if (matcher.methods().stream().anyMatch(candidate -> candidate.name().equals(method))
                    && matcher.patterns().stream().anyMatch(pattern -> pattern.matches(path))) {
                return true;
            }
        }
        return false;
    }

}
