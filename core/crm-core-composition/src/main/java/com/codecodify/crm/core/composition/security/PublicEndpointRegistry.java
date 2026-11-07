package com.codecodify.crm.core.composition.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;

import java.util.List;

/**
 * 匿名端点登记器：从最终 RequestMappingHandlerMapping 发现并审核匿名规则，发布不可变匹配器。
 * 单例初始化阶段（MVC 注册完成后）执行审核；审核异常使启动失败。审核完成前 matches 恒为 false，
 * 不以默认全放行兜底。同时作为 Spring Security 的 RequestMatcher，被安全链放行与 Token 过滤器
 * 跳过认证复用同一份规则。仅在 Servlet Web 应用生效；由 SecurityConfiguration 显式导入。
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
