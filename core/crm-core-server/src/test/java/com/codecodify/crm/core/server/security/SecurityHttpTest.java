package com.codecodify.crm.core.server.security;

import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.auth.application.AuthApplicationService;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginCommand;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginResult;
import com.codecodify.crm.core.modules.system.dept.application.DeptApplicationService;
import com.codecodify.crm.core.modules.system.user.application.UserApplicationService;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 统一安全链的真实 HTTP 行为测试：仅认证服务使用 Mock，Token 过滤器、请求鉴权、方法安全、
 * 强制改密拦截、匿名放行与统一错误响应均使用真实安全配置。
 */
@SpringBootTest(classes = com.codecodify.crm.core.server.CoreApplication.class, properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:1/security_http?connectTimeout=250",
        "spring.datasource.username=security-check", "spring.datasource.password=security-check",
        "spring.flyway.enabled=false"})
class SecurityHttpTest {

    private static final LoginUser FULL_ACCESS = new LoginUser(1L, 100L, Set.of(
            "system:user:create", "system:user:update", "system:user:delete", "system:user:query",
            "system:dept:query"), Set.of("BOSS"), false);
    private static final LoginUser LIMITED = new LoginUser(2L, 100L, Set.of("system:dept:query"),
            Set.of("SALES"), false);
    private static final LoginUser MUST_CHANGE = new LoginUser(9L, null, Set.of("system:dept:query"),
            Set.of("BOSS"), true);

    @Autowired
    WebApplicationContext context;
    @MockitoBean
    DeptApplicationService deptService;
    @MockitoBean
    UserApplicationService userService;
    @MockitoBean
    AuthApplicationService authService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        Filter securityChain = context.getBean("springSecurityFilterChain", Filter.class);
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityChain).build();
        when(authService.authenticate("full")).thenReturn(Optional.of(FULL_ACCESS));
        when(authService.authenticate("limited")).thenReturn(Optional.of(LIMITED));
        when(authService.authenticate("mustchange")).thenReturn(Optional.of(MUST_CHANGE));
        when(authService.authenticate("bad")).thenReturn(Optional.empty());
    }

    @Test
    void protectedEndpointWithoutTokenReturnsUnauthorizedWithChallenge() throws Exception {
        mvc.perform(get("/admin-api/system/dept/list"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").isString());
    }

    @Test
    void protectedEndpointWithInvalidBearerReturnsUnauthorized() throws Exception {
        mvc.perform(get("/admin-api/system/dept/list").header("Authorization", "Bearer bad"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void authenticatedWithoutPermissionReturnsForbidden() throws Exception {
        mvc.perform(get("/admin-api/system/user/page").header("Authorization", "Bearer limited"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void authenticatedWithPermissionSucceedsThroughTheRealChain() throws Exception {
        when(deptService.getDeptList(any())).thenReturn(List.of());
        mvc.perform(get("/admin-api/system/dept/list").header("Authorization", "Bearer full"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
    }

    @Test
    void onlyPostLoginIsAnonymousNeighborsAndOtherMethodsRequireLogin() throws Exception {
        when(authService.login(any())).thenReturn(new LoginResult("tok", Instant.now(), FULL_ACCESS));
        mvc.perform(post("/admin-api/system/auth/login").contentType(APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"secret1\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").value("tok"));
        mvc.perform(get("/admin-api/system/auth/login")).andExpect(status().isUnauthorized());
        mvc.perform(post("/admin-api/system/auth/login/").contentType(APPLICATION_JSON)
                .content("{\"username\":\"admin\",\"password\":\"secret1\"}")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/admin-api/system/auth/logout")).andExpect(status().isUnauthorized());
    }

    @Test
    void passwordChangeRequiredIdentityMayOnlyChangePasswordOrLogout() throws Exception {
        mvc.perform(get("/admin-api/system/dept/list").header("Authorization", "Bearer mustchange"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/admin-api/system/user/update-password").contentType(APPLICATION_JSON)
                        .header("Authorization", "Bearer mustchange")
                        .content("{\"oldPassword\":\"old-secret\",\"newPassword\":\"new-secret\"}"))
                .andExpect(status().isOk());
        mvc.perform(delete("/admin-api/system/auth/logout").header("Authorization", "Bearer mustchange"))
                .andExpect(status().isNoContent());
    }

    @Test
    void loginWithStaleBearerStillProcessesAsCredentialLogin() throws Exception {
        when(authService.login(any())).thenReturn(new LoginResult("fresh", Instant.now(), FULL_ACCESS));
        mvc.perform(post("/admin-api/system/auth/login").contentType(APPLICATION_JSON)
                        .header("Authorization", "Bearer stale-token")
                        .content("{\"username\":\"admin\",\"password\":\"secret1\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").value("fresh"));
    }

    @Test
    void unifiedErrorBodyShapeMatchesAcrossFilterAndController() throws Exception {
        MockHttpServletResponse response = mvc.perform(get("/admin-api/system/dept/list"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse();
        assertThat(response.getContentAsString()).contains("\"code\"").contains("\"message\"");
    }

    @Test
    void databaseAndTransactionFailuresReturnServiceUnavailableOnBothAuthPaths() throws Exception {
        for (RuntimeException fault : List.of(new CannotCreateTransactionException("test transaction unavailable"),
                new DataAccessResourceFailureException("test database unavailable"))) {
            doThrow(fault).when(authService).authenticate("unavailable");
            doThrow(fault).when(authService).login(any());
            mvc.perform(get("/admin-api/system/dept/list").header("Authorization", "Bearer unavailable"))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.code").value(503)).andExpect(jsonPath("$.message").value("服务暂不可用"));
            mvc.perform(post("/admin-api/system/auth/login").contentType(APPLICATION_JSON)
                            .content("{\"username\":\"admin\",\"password\":\"secret1\"}"))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.code").value(503)).andExpect(jsonPath("$.message").value("服务暂不可用"));
        }
    }

    @Test
    void loginCredentialsFailureAndOtherBusinessErrorsHaveDistinctStatuses() throws Exception {
        when(authService.login(any())).thenThrow(new BusinessException(SystemErrorCodes.AUTH_LOGIN_FAILED),
                new BusinessException(SystemErrorCodes.SYSTEM_CONCURRENT_MODIFICATION));
        var loginRequest = post("/admin-api/system/auth/login").contentType(APPLICATION_JSON)
                .content("{\"username\":\"admin\",\"password\":\"secret1\"}");
        mvc.perform(loginRequest).andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.code").value(SystemErrorCodes.AUTH_LOGIN_FAILED.code()));
        mvc.perform(loginRequest).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(SystemErrorCodes.SYSTEM_CONCURRENT_MODIFICATION.code()));
    }

    @Test
    void loginProjectsLargeIdsAsStringsAndBoundsRequestMetadata() throws Exception {
        var user = new LoginUser(9_007_199_254_740_993L, 9_007_199_254_740_995L, Set.of(), Set.of(), false);
        when(authService.login(any())).thenReturn(new LoginResult("tok", Instant.now(), user));
        mvc.perform(post("/admin-api/system/auth/login").contentType(APPLICATION_JSON)
                        .header("User-Agent", "a".repeat(600))
                        .content("{\"username\":\"admin\",\"password\":\"secret1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userInfo.id").isString())
                .andExpect(jsonPath("$.userInfo.deptId").isString())
                .andExpect(jsonPath("$.userInfo.id").value("9007199254740993"))
                .andExpect(jsonPath("$.userInfo.deptId").value("9007199254740995"));
        verify(authService).login(argThat((LoginCommand command) -> "a".repeat(512).equals(command.userAgent())));
    }
}
