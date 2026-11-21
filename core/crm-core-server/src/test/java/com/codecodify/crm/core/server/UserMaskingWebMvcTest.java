package com.codecodify.crm.core.server;

import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;
import com.codecodify.crm.core.modules.system.auth.application.AuthApplicationService;
import com.codecodify.crm.core.modules.system.dept.infrastructure.persistence.DeptPersistenceAdapter;
import com.codecodify.crm.core.modules.system.sensitive.application.MaskingContextHolder;
import com.codecodify.crm.core.modules.system.user.application.dto.UserPageView;
import com.codecodify.crm.core.modules.system.user.application.dto.UserView;
import com.codecodify.crm.core.modules.system.user.infrastructure.persistence.UserPersistenceAdapter;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 真实 Security 过滤链 + MaskingResponseAdvice + SensitiveJacksonModule 的全栈脱敏 WebMvc 集成测试。
 */
@SpringBootTest(classes = CoreApplication.class, properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:1/user_masking_web?connectTimeout=250",
        "spring.datasource.username=masking-check", "spring.datasource.password=masking-check",
        "spring.flyway.enabled=false"})
class UserMaskingWebMvcTest {

    private static final UserView SAMPLE_USER = new UserView(
            105L,
            "alice",
            "Alice",
            10L,
            "alice@example.com",
            "13812345678",
            LocalTime.of(9, 0),
            LocalTime.of(18, 0),
            false,
            0,
            "vip客户",
            Instant.parse("2026-11-10T08:00:00Z"));

    private static final LoginUser QUERY_ONLY = new LoginUser(
            1L, 10L, Set.of("system:user:query"), Set.of("SALES"), false);
    private static final LoginUser EMAIL_PLAIN = new LoginUser(
            2L, 10L, Set.of("system:user:query", "system:user:plain"), Set.of("MANAGER"), false);
    private static final LoginUser MOBILE_PLAIN = new LoginUser(
            3L, 10L, Set.of("system:user:query", "system:user:plain-mobile"), Set.of("MANAGER"), false);
    private static final LoginUser ALL_PLAIN = new LoginUser(
            4L, 10L, Set.of("system:user:query", "system:user:plain", "system:user:plain-mobile"),
            Set.of("BOSS"), false);
    private static final LoginUser NO_USER_QUERY = new LoginUser(
            5L, 10L, Set.of("system:dept:query"), Set.of("SALES"), false);

    @Autowired
    WebApplicationContext context;
    @MockitoBean
    UserPersistenceAdapter persistence;
    @MockitoBean
    DeptPersistenceAdapter deptPersistence;
    @MockitoBean
    PlatformTransactionManager transactions;
    @MockitoBean
    AuthApplicationService authService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        Filter securityChain = context.getBean("springSecurityFilterChain", Filter.class);
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityChain).build();
        MaskingContextHolder.clear();
        when(transactions.getTransaction(any())).thenAnswer(invocation -> new SimpleTransactionStatus());
        when(authService.authenticate("query-only")).thenReturn(Optional.of(QUERY_ONLY));
        when(authService.authenticate("email-plain")).thenReturn(Optional.of(EMAIL_PLAIN));
        when(authService.authenticate("mobile-plain")).thenReturn(Optional.of(MOBILE_PLAIN));
        when(authService.authenticate("all-plain")).thenReturn(Optional.of(ALL_PLAIN));
        when(authService.authenticate("no-query")).thenReturn(Optional.of(NO_USER_QUERY));
        when(persistence.getUser(105L)).thenReturn(Optional.of(SAMPLE_USER));
        when(persistence.getUserPage(any())).thenReturn(new UserPageView(1L, List.of(SAMPLE_USER)));
    }

    @Test
    void pageAlwaysMasksSensitiveFieldsEvenWithPlainPermissionsAndBypassQueryParams() throws Exception {
        mvc.perform(get("/admin-api/system/user/page")
                        .header("Authorization", "Bearer all-plain")
                        .param("mask", "false")
                        .param("plain", "true")
                        .param("maskingMode", "BY_PERMISSION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.list[0].id").value("105"))
                .andExpect(jsonPath("$.list[0].email").value("a***@example.com"))
                .andExpect(jsonPath("$.list[0].mobile").value("138****5678"))
                .andExpect(jsonPath("$.list[0].remark").value("vip客户"));

        assertThat(MaskingContextHolder.getMode()).isEqualTo(MaskingMode.ALWAYS_MASKED);
        assertThat(context.getBean(HikariDataSource.class).isRunning()).isFalse();
    }

    @Test
    void getMasksBothEmailAndMobileWhenCallerLacksPlainPermissions() throws Exception {
        mvc.perform(get("/admin-api/system/user/get")
                        .param("id", "105")
                        .param("plain", "true")
                        .param("mask", "false")
                        .header("Authorization", "Bearer query-only"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("105"))
                .andExpect(jsonPath("$.email").value("a***@example.com"))
                .andExpect(jsonPath("$.mobile").value("138****5678"));

        assertThat(MaskingContextHolder.getMode()).isEqualTo(MaskingMode.ALWAYS_MASKED);
    }

    @Test
    void getSelectivelyRevealsEmailOrMobileAccordingToIndependentPermissions() throws Exception {
        mvc.perform(get("/admin-api/system/user/get")
                        .param("id", "105")
                        .header("Authorization", "Bearer email-plain"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.mobile").value("138****5678"));

        mvc.perform(get("/admin-api/system/user/get")
                        .param("id", "105")
                        .header("Authorization", "Bearer mobile-plain"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("a***@example.com"))
                .andExpect(jsonPath("$.mobile").value("13812345678"));

        mvc.perform(get("/admin-api/system/user/get")
                        .param("id", "105")
                        .header("Authorization", "Bearer all-plain"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.mobile").value("13812345678"));

        assertThat(MaskingContextHolder.getMode()).isEqualTo(MaskingMode.ALWAYS_MASKED);
    }

    @Test
    void cleanupFilterResetsMaskingContextEvenOnForbiddenResponse() throws Exception {
        MaskingContextHolder.setMode(MaskingMode.BY_PERMISSION);
        try {
            mvc.perform(get("/admin-api/system/user/get")
                            .param("id", "105")
                            .header("Authorization", "Bearer no-query"))
                    .andExpect(status().isForbidden());

            assertThat(MaskingContextHolder.getMode()).isEqualTo(MaskingMode.ALWAYS_MASKED);
        } finally {
            MaskingContextHolder.clear();
        }
    }
}
