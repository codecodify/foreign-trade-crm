package com.codecodify.crm.core.server.security;

import com.codecodify.crm.core.composition.security.EndpointAuthorizationAudit;
import jakarta.annotation.security.DenyAll;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.annotation.Secured;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.util.pattern.PathPattern;

import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 启动期匿名接口审核测试：验证合法放行以及冲突、类级 @PermitAll、路径变量、路由重叠、空扫描时的拒绝逻辑。 */
class EndpointAuthorizationAuditTest {

    private final EndpointAuthorizationAudit audit = new EndpointAuthorizationAudit();
    private final Fixtures fixtures = new Fixtures();

    private Map<RequestMappingInfo, HandlerMethod> single(String path, RequestMethod method, String handler)
            throws Exception {
        Method m = Fixtures.class.getDeclaredMethod(handler);
        RequestMappingInfo info = RequestMappingInfo.paths(path).methods(method).build();
        Map<RequestMappingInfo, HandlerMethod> map = new LinkedHashMap<>();
        map.put(info, new HandlerMethod(fixtures, m));
        return map;
    }

    @Test
    void publishesMethodLevelPermitAllWithFixedPathAndMethod() throws Exception {
        var anonymous = audit.audit(single("/admin-api/system/auth/login", RequestMethod.POST, "login"));
        assertThat(anonymous).hasSize(1);
        assertThat(anonymous.get(0).methods()).containsExactly(RequestMethod.POST);
        assertThat(anonymous.get(0).patterns()).extracting(PathPattern::getPatternString)
                .containsExactly("/admin-api/system/auth/login");
    }

    @Test
    void protectedMethodsAreNotPublishedAsAnonymous() throws Exception {
        assertThat(audit.audit(single("/admin-api/system/user/page", RequestMethod.GET, "page"))).isEmpty();
    }

    @Test
    void emptyScanIsRejected() {
        assertThatThrownBy(() -> audit.audit(Map.of()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("MVC");
    }

    @Test
    void permitAllMixedWithPreAuthorizeIsAConflict() throws Exception {
        assertThatThrownBy(() -> audit.audit(single("/x", RequestMethod.POST, "conflict")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("混用授权注解");
    }

    @Test
    void permitAllWithRolesAllowedIsAConflict() throws Exception {
        assertThatThrownBy(() -> audit.audit(single("/x", RequestMethod.POST, "rolesConflict")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("混用授权注解");
    }

    @Test
    void pathVariableAnonymousMappingIsRejected() throws Exception {
        assertThatThrownBy(() -> audit.audit(single("/bad/{id}", RequestMethod.GET, "login")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("通配符或路径变量");
    }

    @Test
    void anonymousMappingWithoutMethodLimitIsRejected() throws Exception {
        RequestMappingInfo info = RequestMappingInfo.paths("/nomethod").build();
        Method m = Fixtures.class.getDeclaredMethod("login");
        Map<RequestMappingInfo, HandlerMethod> map = new LinkedHashMap<>();
        map.put(info, new HandlerMethod(fixtures, m));
        assertThatThrownBy(() -> audit.audit(map))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("HTTP 方法");
    }

    @Test
    void classLevelPermitAllIsRejectedAsBroadDeclaration() throws Exception {
        Method m = ClassLevelPermitAll.class.getDeclaredMethod("plain");
        RequestMappingInfo info = RequestMappingInfo.paths("/broad").methods(RequestMethod.GET).build();
        Map<RequestMappingInfo, HandlerMethod> map = new LinkedHashMap<>();
        map.put(info, new HandlerMethod(new ClassLevelPermitAll(), m));
        assertThatThrownBy(() -> audit.audit(map))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("类/接口/基类");
    }

    @Test
    void anonymousPathOverlappingAnotherMappingIsRejected() throws Exception {
        Method login = Fixtures.class.getDeclaredMethod("login");
        Method page = Fixtures.class.getDeclaredMethod("page");
        Map<RequestMappingInfo, HandlerMethod> map = new LinkedHashMap<>();
        map.put(RequestMappingInfo.paths("/dup").methods(RequestMethod.POST).build(),
                new HandlerMethod(fixtures, login));
        // 受保护的路径变量映射可匹配同一 /dup 请求：与匿名端点重叠。
        map.put(RequestMappingInfo.paths("/{seg}").methods(RequestMethod.POST).build(),
                new HandlerMethod(fixtures, page));
        assertThatThrownBy(() -> audit.audit(map))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("重叠");
    }

    @Test
    void questionMarkCannotMakeAProtectedLiteralRouteAnonymous() throws Exception {
        var mappings = single("/public/?", RequestMethod.POST, "login");
        mappings.putAll(single("/public/x", RequestMethod.POST, "page"));
        assertThatThrownBy(() -> audit.audit(mappings))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("通配符或路径变量");
    }

    @Test
    void anonymousGetIncludesHeadAndCannotOverlapProtectedHead() throws Exception {
        var mappings = single("/public", RequestMethod.GET, "login");
        assertThat(audit.audit(mappings).getFirst().methods())
                .containsExactlyInAnyOrder(RequestMethod.GET, RequestMethod.HEAD);
        mappings.putAll(single("/public", RequestMethod.HEAD, "page"));
        assertThatThrownBy(() -> audit.audit(mappings))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("重叠");
    }

    static class Fixtures {
        @PermitAll
        @PostMapping("/admin-api/system/auth/login")
        void login() {
        }

        @PreAuthorize("@permission.hasPermission('system:user:query')")
        @GetMapping("/admin-api/system/user/page")
        void page() {
        }

        @PermitAll
        @PreAuthorize("hasRole('X')")
        @PostMapping("/conflict")
        void conflict() {
        }

        @PermitAll
        @RolesAllowed("X")
        @PostMapping("/roles-conflict")
        void rolesConflict() {
        }

        @Secured("X")
        @GetMapping("/plain")
        void plain() {
        }
    }

    @PermitAll
    static class ClassLevelPermitAll {
        @GetMapping("/broad")
        void plain() {
        }
    }

    @SuppressWarnings("unused")
    static class DenyAllFixture {
        @DenyAll
        @PostMapping("/deny")
        void deny() {
        }
    }
}
