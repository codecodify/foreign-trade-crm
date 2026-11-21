package com.codecodify.crm.core.modules.system.auth.adapter.web;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.common.pagination.PageSize;
import com.codecodify.crm.core.modules.system.auth.adapter.web.request.LoginLogPageRequest;
import com.codecodify.crm.core.modules.system.auth.application.AuthApplicationService;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginLogPageQuery;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginLogPageView;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginLogView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 登录日志分页查询控制器单元测试。 */
class LoginLogControllerTest {

    private static final String BASE = "/admin-api/system/login-log";

    private AuthApplicationService authService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        authService = mock(AuthApplicationService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new LoginLogController(authService)).build();
    }

    @Test
    void pageUsesDefaultPaginationAndFormatsLargeIdsAsStrings() throws Exception {
        Instant created = Instant.parse("2026-11-10T08:00:00Z");
        when(authService.getLoginLogPage(any())).thenReturn(new LoginLogPageView(1L, List.of(
                new LoginLogView(9_007_199_254_740_993L, "alice", true, "10.0.0.1", "Mozilla/5.0", "OK", created)
        )));

        mockMvc.perform(get(BASE + "/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.list.length()").value(1))
                .andExpect(jsonPath("$.list[0].id").isString())
                .andExpect(jsonPath("$.list[0].id").value("9007199254740993"))
                .andExpect(jsonPath("$.list[0].username").value("alice"))
                .andExpect(jsonPath("$.list[0].success").value(true))
                .andExpect(jsonPath("$.list[0].ip").value("10.0.0.1"))
                .andExpect(jsonPath("$.list[0].message").value("OK"));

        ArgumentCaptor<LoginLogPageQuery> captor = ArgumentCaptor.forClass(LoginLogPageQuery.class);
        verify(authService).getLoginLogPage(captor.capture());
        LoginLogPageQuery query = captor.getValue();
        assertThat(query.pageNo()).isEqualTo(LoginLogPageQuery.DEFAULT_PAGE_NO);
        assertThat(query.pageSize()).isEqualTo(PageSize.DEFAULT);
        assertThat(query.username()).isNull();
        assertThat(query.ip()).isNull();
        assertThat(query.success()).isNull();
        assertThat(query.startTime()).isNull();
        assertThat(query.endTime()).isNull();
    }

    @Test
    void pageBindsFiltersAndNormalizesPaginationBounds() throws Exception {
        when(authService.getLoginLogPage(any())).thenReturn(new LoginLogPageView(0L, List.of()));

        mockMvc.perform(get(BASE + "/page")
                        .param("pageNo", "0")
                        .param("pageSize", "999")
                        .param("username", "bob")
                        .param("ip", "192.168.")
                        .param("success", "false")
                        .param("startTime", "2026-11-01T00:00:00Z")
                        .param("endTime", "2026-11-10T23:59:59Z"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.list").isArray());

        ArgumentCaptor<LoginLogPageQuery> captor = ArgumentCaptor.forClass(LoginLogPageQuery.class);
        verify(authService).getLoginLogPage(captor.capture());
        LoginLogPageQuery query = captor.getValue();
        assertThat(query.pageNo()).isEqualTo(1);
        assertThat(query.pageSize()).isEqualTo(100);
        assertThat(query.username()).isEqualTo("bob");
        assertThat(query.ip()).isEqualTo("192.168.");
        assertThat(query.success()).isFalse();
        assertThat(query.startTime()).isEqualTo(Instant.parse("2026-11-01T00:00:00Z"));
        assertThat(query.endTime()).isEqualTo(Instant.parse("2026-11-10T23:59:59Z"));
    }

    @Test
    void pageRejectsReversedTimeWindowBeforeQueryingService() {
        assertThatThrownBy(() -> mockMvc.perform(get(BASE + "/page")
                        .param("startTime", "2026-11-11T00:00:00Z")
                        .param("endTime", "2026-11-10T00:00:00Z")))
                .rootCause()
                .isInstanceOfSatisfying(InvalidParameterException.class,
                        ex -> assertThat(ex.getMessage()).contains("startTime"));
        verify(authService, never()).getLoginLogPage(any());
    }

    @Test
    void pageRequiresLoginLogQueryPermission() throws NoSuchMethodException {
        PreAuthorize annotation = LoginLogController.class
                .getMethod("page", LoginLogPageRequest.class)
                .getAnnotation(PreAuthorize.class);
        assertThat(annotation).isNotNull();
        assertThat(annotation.value()).isEqualTo("@permission.hasPermission('system:login-log:query')");
    }
}
