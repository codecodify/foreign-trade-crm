package com.codecodify.crm.core.server;

import com.codecodify.crm.core.modules.system.dept.infrastructure.persistence.DeptPersistenceAdapter;
import com.codecodify.crm.core.modules.system.user.application.dto.UserPageView;
import com.codecodify.crm.core.modules.system.user.domain.model.User;
import com.codecodify.crm.core.modules.system.user.infrastructure.persistence.UserPersistenceAdapter;
import com.codecodify.crm.core.server.security.AuthenticatedRequestsFilter;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.dao.CannotAcquireLockException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import java.sql.SQLException;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 真实用户用例、MVC、参数校验与统一错误映射；存储与事务管理器使用 Mock，真实事务由 UserIT 验证。 */
@SpringBootTest(classes = CoreApplication.class, properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:1/user_web_contract?connectTimeout=250",
        "spring.datasource.username=contract-check", "spring.datasource.password=contract-check",
        "spring.flyway.enabled=false"})
class UserWebErrorResponseTest {
    @Autowired WebApplicationContext context;
    @MockitoBean UserPersistenceAdapter persistence;
    @MockitoBean DeptPersistenceAdapter deptPersistence;
    @MockitoBean PlatformTransactionManager transactions;
    private final JsonMapper mapper = new JsonMapper();
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        when(transactions.getTransaction(any())).thenAnswer(invocation -> new SimpleTransactionStatus());
        // 注入全权限测试身份以通过方法级鉴权、直接验证控制器错误响应格式。
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(new AuthenticatedRequestsFilter()).build();
    }

    @Test
    void invalidProfileFieldsHaveControlledErrorsForBothCreateAndUpdate() throws Exception {
        for (var invalid : List.of(Map.entry("email", "not-an-email"),
                Map.entry("email", "a".repeat(64) + "@" + "b".repeat(60) + ".com"),
                Map.entry("mobile", "1".repeat(33)), Map.entry("remark", "备".repeat(501)))) {
            mvc.perform(post("/admin-api/system/user/create").contentType(APPLICATION_JSON)
                            .content(mapper.writeValueAsString(Map.of("username", "review", "nickname", "员工",
                                    invalid.getKey(), invalid.getValue()))))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400))
                    .andExpect(jsonPath("$.message").isString());
            mvc.perform(put("/admin-api/system/user/update").contentType(APPLICATION_JSON)
                            .content(mapper.writeValueAsString(Map.of("id", "105", invalid.getKey(), invalid.getValue()))))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400))
                    .andExpect(jsonPath("$.message").isString());
        }
        verifyNoInteractions(persistence);
        assertThat(context.getBean(HikariDataSource.class).isRunning()).isFalse();
    }

    @Test
    void fractionalAndNonCanonicalTimesAreRejectedBeforePersistence() throws Exception {
        for (String start : new String[]{"09:00:00.100", "09:00:00.000", "09:00 ", "", "24:00"}) {
            mvc.perform(post("/admin-api/system/user/create").contentType(APPLICATION_JSON)
                            .content(mapper.writeValueAsString(Map.of("username", "review", "nickname", "员工",
                                    "workStartTime", start, "workEndTime", "18:00"))))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
            mvc.perform(put("/admin-api/system/user/update").contentType(APPLICATION_JSON)
                            .content(mapper.writeValueAsString(Map.of("id", "105", "workStartTime", start,
                                    "workEndTime", "18:00"))))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
        }
        verifyNoInteractions(persistence);
    }

    @Test
    void malformedPageDepartmentIdsNeverBecomeAnUnfilteredQuery() throws Exception {
        for (String value : new String[]{"", " ", " 100 ", "01", "+100", "9223372036854775808"}) {
            mvc.perform(get("/admin-api/system/user/page").param("deptId", value))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400))
                    .andExpect(jsonPath("$.message").value("deptId 必须是非负十进制 long 整数"));
        }
        verifyNoInteractions(persistence);
    }

    @Test
    void absentDepartmentFilterAndExplicitNullProfileUpdatesRemainSupported() throws Exception {
        when(persistence.getUserPage(any())).thenReturn(new UserPageView(0, List.of()));
        mvc.perform(get("/admin-api/system/user/page"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        when(persistence.lockById(105L)).thenReturn(Optional.of(User.restore(105L, "review", "hash", "员工",
                null, "old@example.com", "123", new User.LocalTimePair(null, null), false, 0, "旧备注")));
        when(persistence.update(any(), anyLong(), any())).thenReturn(true);
        mvc.perform(put("/admin-api/system/user/update").contentType(APPLICATION_JSON)
                        .content("{\"id\":\"105\",\"email\":null,\"mobile\":null,\"remark\":null}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        assertThat(context.getBean(HikariDataSource.class).isRunning()).isFalse();
    }

    @Test
    void newPasswordRulesHaveTheSameControlledErrorsAtBothHttpEntrypoints() throws Exception {
        for (String password : new String[]{"x", "12345", "      ", "x".repeat(73), "密".repeat(25)}) {
            mvc.perform(post("/admin-api/system/user/create").contentType(APPLICATION_JSON)
                            .content(mapper.writeValueAsString(Map.of("username", "review", "nickname", "员工", "password", password))))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
            mvc.perform(put("/admin-api/system/user/update-password").contentType(APPLICATION_JSON)
                            .content(mapper.writeValueAsString(Map.of("oldPassword", "old-secret", "newPassword", password))))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
        }
        verifyNoInteractions(persistence);
    }

    @Test
    void exhaustedConfirmedDeadlocksHaveAControlledBusinessError() throws Exception {
        when(persistence.lockById(105L)).thenThrow(new CannotAcquireLockException("deadlock",
                new SQLException("deadlock", "40001", 1213)));
        mvc.perform(delete("/admin-api/system/user/delete").param("id", "105"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(SystemErrorCodes.SYSTEM_CONCURRENT_MODIFICATION.code()))
                .andExpect(jsonPath("$.message").value(SystemErrorCodes.SYSTEM_CONCURRENT_MODIFICATION.message()));
        verify(persistence, times(3)).lockById(105L);
        verify(transactions, times(3)).rollback(any());
    }
}
