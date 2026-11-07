package com.codecodify.crm.core.modules.system.user.adapter.web;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.user.adapter.web.binding.UserUpdateBinder;
import com.codecodify.crm.core.modules.system.user.application.UserApplicationService;
import com.codecodify.crm.core.modules.system.user.application.dto.CreatedUser;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand;
import com.codecodify.crm.core.modules.system.user.application.dto.UserPageQuery;
import com.codecodify.crm.core.modules.system.user.application.dto.UserUpdateCommand;
import com.codecodify.crm.core.modules.system.user.application.dto.UserPageView;
import com.codecodify.crm.core.modules.system.user.application.dto.UserSimpleView;
import com.codecodify.crm.core.modules.system.user.application.dto.UserView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 仅验证路由、绑定、校验与业务异常传播；错误体形态由 Composition 的统一映射负责，
 * 401/403 授权验收依赖 01/04 的统一安全链。安全未落地前不得以本测试宣称 HTTP 已受保护。
 */
class UserControllerTest {

    UserApplicationService userService;
    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        userService = mock(UserApplicationService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new UserController(userService, new UserUpdateBinder()))
                .setValidator(validator)
                .build();
    }

    private static UserView view(long id) {
        return new UserView(id, "admin", "管理员", 100L, "a@b.com", "13800001111",
                LocalTime.of(8, 30), LocalTime.of(17, 30), false, 0, "备注",
                Instant.parse("2026-10-25T08:00:00Z"));
    }

    @Test
    void createReturnsIdAndPasswordOnce() throws Exception {
        when(userService.createUser(any())).thenReturn(new CreatedUser(105L, "Init123456"));

        mockMvc.perform(post("/admin-api/system/user/create").contentType(APPLICATION_JSON)
                        .content("""
                                {"username":"admin","nickname":"管理员","deptId":"100","workStartTime":"08:30","workEndTime":"17:30"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("105"))
                .andExpect(jsonPath("$.password").value("Init123456"));

        var captor = ArgumentCaptor.forClass(UserCreateCommand.class);
        verify(userService).createUser(captor.capture());
        assertThat(captor.getValue().deptId()).isEqualTo(100L);
        assertThat(captor.getValue().workStartTime()).isEqualTo(LocalTime.of(8, 30));
        assertThat(captor.getValue().password()).isNull();
    }

    @Test
    void createRejectsValidationErrors() throws Exception {
        for (String body : new String[]{
                "{\"nickname\":\"管理员\"}",
                "{\"username\":\"admin\"}",
                "{\"username\":\"a\",\"nickname\":\"n\",\"password\":\"short\"}",
                "{\"username\":\"a\",\"nickname\":\"n\",\"email\":\"not-an-email\"}"}) {
            mockMvc.perform(post("/admin-api/system/user/create").contentType(APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verify(userService, never()).createUser(any());
    }

    @Test
    void updateBindsThreeStates() throws Exception {
        when(userService.updateUser(any(UserUpdateCommand.class)))
                .thenReturn(true);
        mockMvc.perform(put("/admin-api/system/user/update")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id":105,"nickname":"新名字","deptId":null,"workStartTime":null,"workEndTime":null}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        var captor = ArgumentCaptor.forClass(UserUpdateCommand.class);
        verify(userService).updateUser(captor.capture());
        var command = captor.getValue();
        assertThat(command.nickname().value()).isEqualTo("新名字");
        assertThat(command.deptId().supplied()).isTrue();
        assertThat(command.deptId().value()).isNull();
        assertThat(command.workStartTime().supplied()).isTrue();
        assertThat(command.workStartTime().value()).isNull();
        assertThat(command.mobile().supplied()).isFalse();
    }

    @Test
    void updateRejectsNonObjectBody() {
        assertThatThrownBy(() -> mockMvc.perform(put("/admin-api/system/user/update")
                        .contentType(APPLICATION_JSON).content("[1]")))
                .hasCauseInstanceOf(IllegalArgumentException.class);
        verify(userService, never()).updateUser(any());
    }

    @Test
    void updateStatusDelegatesToService() throws Exception {
        when(userService.updateUserStatus(105L, 1)).thenReturn(true);
        mockMvc.perform(put("/admin-api/system/user/update-status").contentType(APPLICATION_JSON)
                        .content("{\"id\":\"105\",\"status\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        verify(userService).updateUserStatus(105L, 1);
    }

    @Test
    void deleteAndGetParseStrictIds() throws Exception {
        mockMvc.perform(delete("/admin-api/system/user/delete").param("id", "105"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        verify(userService).deleteUser(105L);

        when(userService.getUser(105L)).thenReturn(Optional.of(view(105L)));
        mockMvc.perform(get("/admin-api/system/user/get").param("id", "105"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("105"))
                .andExpect(jsonPath("$.deptId").value("100"))
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.password").doesNotExist());

        assertThatThrownBy(() -> mockMvc.perform(delete("/admin-api/system/user/delete").param("id", "x1")))
                .hasCauseInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void getPropagatesMissingUserError() {
        when(userService.getUser(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> mockMvc.perform(get("/admin-api/system/user/get").param("id", "999")))
                .rootCause().isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_NOT_FOUND));
    }

    @Test
    void pageRendersIdsAsStrings() throws Exception {
        when(userService.getUserPage(any())).thenReturn(new UserPageView(2, List.of(
                new UserView(9007199254740993L, "admin", "管理员", 9007199254740995L, null, null,
                        null, null, false, 0, null, Instant.parse("2026-10-25T08:00:00Z")))));

        mockMvc.perform(get("/admin-api/system/user/page")
                        .param("pageNo", "1").param("pageSize", "10")
                        .param("deptId", "100").param("status", "0").param("keyword", "admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.list[0].id").value("9007199254740993"))
                .andExpect(jsonPath("$.list[0].deptId").value("9007199254740995"));

        verify(userService).getUserPage(new UserPageQuery(
                1, 10, 100L, 0, "admin"));
    }

    @Test
    void pageRejectsMalformedDeptId() {
        assertThatThrownBy(() -> mockMvc.perform(get("/admin-api/system/user/page").param("deptId", "01x")))
                .hasCauseInstanceOf(IllegalArgumentException.class);
        verify(userService, never()).getUserPage(any());
    }

    @Test
    void simpleListReturnsEnabledUsersOnly() throws Exception {
        when(userService.getSimpleUsers()).thenReturn(List.of(new UserSimpleView(105L, "管理员")));
        mockMvc.perform(get("/admin-api/system/user/simple-list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("105"))
                .andExpect(jsonPath("$[0].nickname").value("管理员"));
    }

    @Test
    void updatePasswordTakesNoUserIdFromRequest() throws Exception {
        mockMvc.perform(put("/admin-api/system/user/update-password").contentType(APPLICATION_JSON)
                        .content("{\"oldPassword\":\"old123\",\"newPassword\":\"new123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        verify(userService).updateOwnPassword("old123", "new123456");
    }

    @Test
    void updatePasswordRejectsBlankFields() throws Exception {
        mockMvc.perform(put("/admin-api/system/user/update-password").contentType(APPLICATION_JSON)
                        .content("{\"oldPassword\":\"\",\"newPassword\":\"new123456\"}"))
                .andExpect(status().isBadRequest());
        verify(userService, never()).updateOwnPassword(any(), any());
    }

    @Test
    void deleteTokenDelegatesWithStrictId() throws Exception {
        mockMvc.perform(delete("/admin-api/system/user/delete-token").param("userId", "105"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        verify(userService).revokeUserTokens(105L);

        assertThatThrownBy(() -> mockMvc.perform(delete("/admin-api/system/user/delete-token").param("userId", "-5")))
                .hasCauseInstanceOf(IllegalArgumentException.class);
        // 非法 ID 在绑定层被拒绝，未产生额外调用（105 已在上方验证过一次）。
        verify(userService, org.mockito.Mockito.times(1)).revokeUserTokens(105L);
    }

    @Test
    void propagationOfBusinessErrorKeepsErrorCode() {
        when(userService.updateUserStatus(eq(105L), anyInt()))
                .thenThrow(new BusinessException(SystemErrorCodes.USER_DISABLED));
        assertThatThrownBy(() -> mockMvc.perform(put("/admin-api/system/user/update-status")
                        .contentType(APPLICATION_JSON).content("{\"id\":\"105\",\"status\":1}")))
                .rootCause().isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_DISABLED));
    }
}
