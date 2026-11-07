package com.codecodify.crm.core.composition.security;

import org.springframework.http.server.PathContainer;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.pattern.PathPattern;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 匿名端点审核：从真实 MVC 映射读取方法级 {@code @PermitAll}，校验其合法性并检测与受保护
 * 映射的重叠。审核异常必须使启动失败；清单是从真实映射生成的派生结果，不另维护 URL 白名单。
 * Core M1 业务匿名端点只有 POST login。由 SecurityConfiguration 显式导入。
 * <p>注解一律按类型名字符串判定，避免跨类加载器的注解 Class 身份差异导致漏判。
 */
public class EndpointAuthorizationAudit {

    private static final String PERMIT_ALL = "jakarta.annotation.security.PermitAll";
    private static final String PRE_AUTHORIZE = "org.springframework.security.access.prepost.PreAuthorize";
    private static final String POST_AUTHORIZE = "org.springframework.security.access.prepost.PostAuthorize";
    private static final String SECURED = "org.springframework.security.access.annotation.Secured";
    private static final String ROLES_ALLOWED = "jakarta.annotation.security.RolesAllowed";
    private static final String DENY_ALL = "jakarta.annotation.security.DenyAll";

    /**
     * 审核并返回匿名端点清单。
     *
     * @param handlerMethods 最终 RequestMappingHandlerMapping 的真实映射
     * @throws IllegalStateException 任何配置冲突、宽范围声明、非法映射或重叠
     */
    public List<AnonymousEndpoint> audit(Map<RequestMappingInfo, ?> handlerMethods) {
        if (handlerMethods == null || handlerMethods.isEmpty()) {
            throw new IllegalStateException("未发现任何 MVC 映射，拒绝发布匿名规则（不能把空结果当成功）");
        }
        List<AnonymousEndpoint> anonymous = new ArrayList<>();
        for (Map.Entry<RequestMappingInfo, ?> entry : handlerMethods.entrySet()) {
            RequestMappingInfo info = entry.getKey();
            Set<String> patternValues = info.getPatternValues();
            if (patternValues == null || patternValues.isEmpty()) {
                // 非路径型内部映射，不参与匿名审核。
                continue;
            }
            var handlerMethod = (org.springframework.web.method.HandlerMethod) entry.getValue();
            Method method = handlerMethod.getMethod();
            if (typeDeclaresPermitAll(handlerMethod.getBeanType())) {
                throw new IllegalStateException("@PermitAll 只允许标在具体 MVC 方法，不得放在类/接口/基类: "
                        + handlerMethod.getBeanType().getName());
            }
            if (!hasAnnotationNamed(method, PERMIT_ALL)) {
                if (hasMetaAnnotationNamed(method, PERMIT_ALL)) {
                    throw new IllegalStateException("@PermitAll 不得经组合/元注解声明: " + method);
                }
                continue;
            }
            List<String> conflicts = authorizationAnnotationsOn(method);
            if (!conflicts.isEmpty()) {
                throw new IllegalStateException("匿名端点不得混用授权注解 " + conflicts + ": " + method);
            }
            AnonymousEndpoint anon = validateAnonymousMapping(info, method);
            checkOverlap(anon, info, handlerMethods.keySet());
            anonymous.add(anon);
        }
        return List.copyOf(anonymous);
    }

    /** 从处理器映射适配器取真实映射；仅审核注解驱动的 RequestMappingHandlerMapping。 */
    public Map<RequestMappingInfo, ?> handlerMethodsOf(RequestMappingHandlerMapping mapping) {
        return mapping.getHandlerMethods();
    }

    /** 校验匿名映射：必须限定 HTTP 方法、固定路径、无 params/consumes/produces/headers 限定。 */
    private AnonymousEndpoint validateAnonymousMapping(RequestMappingInfo info, Method method) {
        Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
        if (methods.isEmpty()) {
            throw new IllegalStateException("匿名映射必须限定 HTTP 方法（不接受无方法限制）: " + method);
        }
        Set<PathPattern> patterns = parsedPatterns(info);
        for (PathPattern pattern : patterns) {
            if (pattern.hasPatternSyntax()) {
                throw new IllegalStateException("匿名映射不接受通配符或路径变量: " + pattern);
            }
        }
        if (!info.getParamsCondition().getExpressions().isEmpty()
                || !info.getConsumesCondition().getExpressions().isEmpty()
                || !info.getProducesCondition().getExpressions().isEmpty()
                || !info.getHeadersCondition().getExpressions().isEmpty()) {
            throw new IllegalStateException("M1 匿名映射不接受 params/consumes/produces/headers 限定: " + method);
        }
        // MVC 将 GET 映射也用于 HEAD；审核和放行须使用同一组有效方法。
        EnumSet<RequestMethod> effectiveMethods = EnumSet.copyOf(methods);
        if (effectiveMethods.contains(RequestMethod.GET)) {
            effectiveMethods.add(RequestMethod.HEAD);
        }
        return new AnonymousEndpoint(effectiveMethods, patterns);
    }

    /**
     * 重叠检测：匿名映射 A（固定路径、显式方法、无其他限定）与任一其他映射 B 若存在
     * 某请求同时匹配两者即冲突。因 A 无其他限定，路径可匹配且方法可共存即冲突；
     * 跳过 A 自身（身份比较），避免合法匿名端点被判自重叠。
     */
    private void checkOverlap(AnonymousEndpoint anon, RequestMappingInfo self, Set<RequestMappingInfo> allMappings) {
        for (RequestMappingInfo other : allMappings) {
            if (other == self) {
                continue;
            }
            Set<RequestMethod> otherMethods = other.getMethodsCondition().getMethods();
            if (!methodsOverlap(anon.methods(), otherMethods)) {
                continue;
            }
            for (PathPattern literal : anon.patterns()) {
                PathContainer path = PathContainer.parsePath(literal.getPatternString());
                for (PathPattern otherPattern : parsedPatterns(other)) {
                    if (otherPattern.matches(path)) {
                        throw new IllegalStateException("匿名映射与其他映射重叠: "
                                + anon.methods() + " " + anon.patterns() + " 与 " + otherPattern);
                    }
                }
            }
        }
    }

    private static Set<PathPattern> parsedPatterns(RequestMappingInfo mapping) {
        var condition = mapping.getPathPatternsCondition();
        if (condition == null) {
            throw new IllegalStateException("匿名端点审核需要 MVC PathPattern: " + mapping);
        }
        return condition.getPatterns();
    }

    private static boolean methodsOverlap(Set<RequestMethod> a, Set<RequestMethod> b) {
        return b.isEmpty() || a.stream().anyMatch(method -> b.contains(method)
                || method == RequestMethod.HEAD && b.contains(RequestMethod.GET));
    }

    private static List<String> authorizationAnnotationsOn(Method method) {
        List<String> found = new ArrayList<>();
        if (hasAnnotationNamed(method, PRE_AUTHORIZE)) {
            found.add("@PreAuthorize");
        }
        if (hasAnnotationNamed(method, POST_AUTHORIZE)) {
            found.add("@PostAuthorize");
        }
        if (hasAnnotationNamed(method, SECURED)) {
            found.add("@Secured");
        }
        if (hasAnnotationNamed(method, ROLES_ALLOWED)) {
            found.add("@RolesAllowed");
        }
        if (hasAnnotationNamed(method, DENY_ALL)) {
            found.add("@DenyAll");
        }
        return found;
    }

    /** 元素上是否直接声明了指定名字的注解。 */
    private static boolean hasAnnotationNamed(Method method, String annotationName) {
        for (Annotation annotation : method.getAnnotations()) {
            if (annotation.annotationType().getName().equals(annotationName)) {
                return true;
            }
        }
        return false;
    }

    /** 元素上的注解是否某一个是元注解了指定名字的注解（组合注解）。 */
    private static boolean hasMetaAnnotationNamed(Method method, String annotationName) {
        for (Annotation annotation : method.getAnnotations()) {
            for (Annotation meta : annotation.annotationType().getAnnotations()) {
                if (meta.annotationType().getName().equals(annotationName)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 类型层级（类、父类、接口）是否声明 @PermitAll；用于拒绝宽范围匿名。 */
    private static boolean typeDeclaresPermitAll(Class<?> type) {
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            if (typeHasAnnotationNamed(current, PERMIT_ALL)) {
                return true;
            }
            for (Class<?> iface : current.getInterfaces()) {
                if (typeHasAnnotationNamed(iface, PERMIT_ALL)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean typeHasAnnotationNamed(Class<?> type, String annotationName) {
        for (Annotation annotation : type.getAnnotations()) {
            if (annotation.annotationType().getName().equals(annotationName)) {
                return true;
            }
        }
        return false;
    }
}
