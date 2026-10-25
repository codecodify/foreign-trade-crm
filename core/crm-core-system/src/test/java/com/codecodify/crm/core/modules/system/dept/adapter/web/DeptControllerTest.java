package com.codecodify.crm.core.modules.system.dept.adapter.web;

import com.codecodify.crm.core.modules.system.dept.adapter.web.binding.DeptUpdateBinder;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptView;
import com.codecodify.crm.core.modules.system.dept.application.DeptApplicationService;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptCreateCommand;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptListQuery;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptTreeNode;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptUpdateCommand;
import com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
class DeptControllerTest {

    DeptApplicationService deptService;
    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        deptService = mock(DeptApplicationService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new DeptController(deptService, new DeptUpdateBinder()))
                .setValidator(validator)
                .build();
    }

    private static DeptView dept(long id, long parentId, String name) {
        return new DeptView(id, parentId, name, null, 0, 0,
                Instant.parse("2026-10-25T08:00:00Z"));
    }

    @Test
    void createReturnsNewId() throws Exception {
        when(deptService.createDept(any(DeptCreateCommand.class))).thenReturn(105L);

        mockMvc.perform(post("/admin-api/system/dept/create")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"name":"销售一部","parentId":100,"sort":1,"status":0}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("105"));

        verify(deptService).createDept(new DeptCreateCommand("销售一部", 100L, null, 1, 0));
    }

    @Test
    void createRejectsBlankName() throws Exception {
        mockMvc.perform(post("/admin-api/system/dept/create")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"name":" ","parentId":100}
                                """))
                .andExpect(status().isBadRequest());

        verify(deptService, never()).createDept(any());
    }

    @Test
    void createAcceptsStringIdsAndReturnsAStringIdWithoutPrecisionLoss() throws Exception {
        when(deptService.createDept(any(DeptCreateCommand.class))).thenReturn(9007199254740993L);

        mockMvc.perform(post("/admin-api/system/dept/create").contentType(APPLICATION_JSON)
                        .content("""
                                {"name":"大 ID 部门","parentId":"9007199254740993","leaderUserId":"9223372036854775807"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.id").value("9007199254740993"));

        verify(deptService).createDept(new DeptCreateCommand("大 ID 部门", 9007199254740993L,
                Long.MAX_VALUE, null, null));
    }

    @Test
    void createRejectsMissingNullAndInvalidParentIds() throws Exception {
        for (String body : new String[]{"{\"name\":\"部门\"}", "{\"name\":\"部门\",\"parentId\":null}",
                "{\"name\":\"部门\",\"parentId\":1.1}", "{\"name\":\"部门\",\"parentId\":\"1e3\"}",
                "{\"name\":\"部门\",\"parentId\":\"9223372036854775808\"}"}) {
            mockMvc.perform(post("/admin-api/system/dept/create").contentType(APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verify(deptService, never()).createDept(any());
    }

    @Test
    void createRejectsNonIntegerSortAndStatusWithoutCallingService() throws Exception {
        for (String field : new String[]{"sort", "status"}) {
            for (String token : new String[]{"3.7", "1.0", "1e0", "\"1\"", "\"\"", "true", "{}", "[]",
                    "2147483648", "-2147483649"}) {
                mockMvc.perform(post("/admin-api/system/dept/create").contentType(APPLICATION_JSON)
                                .content("{\"name\":\"部门\",\"parentId\":100,\"" + field + "\":" + token + "}"))
                        .andExpect(status().isBadRequest());
            }
        }
        verify(deptService, never()).createDept(any());
    }

    @Test
    void createPreservesIntegerBoundsAndNullableDefaults() throws Exception {
        when(deptService.createDept(any(DeptCreateCommand.class))).thenReturn(105L);
        for (String values : new String[]{"\"sort\":-2147483648,\"status\":0",
                "\"sort\":2147483647,\"status\":1", "\"sort\":null,\"status\":null"}) {
            mockMvc.perform(post("/admin-api/system/dept/create").contentType(APPLICATION_JSON)
                            .content("{\"name\":\"部门\",\"parentId\":100," + values + "}"))
                    .andExpect(status().isOk());
        }
        verify(deptService).createDept(new DeptCreateCommand("部门", 100L, null, Integer.MIN_VALUE, 0));
        verify(deptService).createDept(new DeptCreateCommand("部门", 100L, null, Integer.MAX_VALUE, 1));
        verify(deptService).createDept(new DeptCreateCommand("部门", 100L, null, null, null));
    }

    @Test
    void detailAndListRenderAllIdFieldsAsStrings() throws Exception {
        DeptView item = new DeptView(9007199254740993L, 9007199254740995L, "大 ID 部门",
                Long.MAX_VALUE, 0, 0, Instant.parse("2026-10-25T08:00:00Z"));
        when(deptService.getDept(9007199254740993L)).thenReturn(Optional.of(item));
        when(deptService.getDeptList(any())).thenReturn(List.of(item));

        mockMvc.perform(get("/admin-api/system/dept/get").param("id", "9007199254740993"))
                .andExpect(jsonPath("$.id").value("9007199254740993"))
                .andExpect(jsonPath("$.parentId").value("9007199254740995"))
                .andExpect(jsonPath("$.leaderUserId").value("9223372036854775807"));
        mockMvc.perform(get("/admin-api/system/dept/list"))
                .andExpect(jsonPath("$[0].id").isString())
                .andExpect(jsonPath("$[0].parentId").isString())
                .andExpect(jsonPath("$[0].leaderUserId").isString());
    }

    @Test
    void updateBindsThreeStates() throws Exception {
        when(deptService.updateDept(any(DeptUpdateCommand.class))).thenReturn(true);
        mockMvc.perform(put("/admin-api/system/dept/update")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id":105,"name":"销售二部","leaderUserId":null,"sort":2}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        var captor = ArgumentCaptor.forClass(DeptUpdateCommand.class);
        verify(deptService).updateDept(captor.capture());
        DeptUpdateCommand command = captor.getValue();
        assertThat(command.name()).isEqualTo(new FieldChange<>(true, "销售二部"));
        assertThat(command.leaderUserId()).isEqualTo(new FieldChange<>(true, null));
        assertThat(command.sort()).isEqualTo(new FieldChange<>(true, 2));
        assertThat(command.parentId().supplied()).isFalse();
        assertThat(command.status().supplied()).isFalse();
    }

    @Test
    void updateDoesNotReportSuccessWhenServiceReturnsFalse() throws Exception {
        when(deptService.updateDept(any(DeptUpdateCommand.class))).thenReturn(false);

        mockMvc.perform(put("/admin-api/system/dept/update")
                        .contentType(APPLICATION_JSON).content("{\"id\":105}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void updatePropagatesMissingTargetError() {
        when(deptService.updateDept(any(DeptUpdateCommand.class)))
                .thenThrow(new BusinessException(SystemErrorCodes.DEPT_NOT_FOUND));

        assertThatThrownBy(() -> mockMvc.perform(put("/admin-api/system/dept/update")
                        .contentType(APPLICATION_JSON).content("{\"id\":105}")))
                .rootCause().isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_NOT_FOUND));
    }

    @Test
    void updateRejectsNullOnNonNullField() {
        assertThatThrownBy(() -> mockMvc.perform(put("/admin-api/system/dept/update")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id":105,"parentId":null}
                                """)))
                .rootCause()
                .isInstanceOfSatisfying(IllegalArgumentException.class,
                        ex -> assertThat(ex.getMessage()).contains("parentId"));

        verify(deptService, never()).updateDept(any());
    }

    @Test
    void deleteDelegatesToService() throws Exception {
        mockMvc.perform(delete("/admin-api/system/dept/delete").param("id", "105"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(deptService).deleteDept(105L);
    }

    @Test
    void getReturnsDeptResponseWithoutAncestors() throws Exception {
        when(deptService.getDept(105L)).thenReturn(Optional.of(dept(105L, 103L, "销售一部")));

        mockMvc.perform(get("/admin-api/system/dept/get").param("id", "105"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("105"))
                .andExpect(jsonPath("$.parentId").value("103"))
                .andExpect(jsonPath("$.name").value("销售一部"))
                .andExpect(jsonPath("$.createTime").value("2026-10-25T08:00:00Z"))
                .andExpect(jsonPath("$.ancestors").doesNotExist());
    }

    @Test
    void getPropagatesBusinessErrorForMissingDept() {
        when(deptService.getDept(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> mockMvc.perform(get("/admin-api/system/dept/get").param("id", "999")))
                .rootCause()
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_NOT_FOUND));
    }

    @Test
    void getRequiresIdParameter() throws Exception {
        mockMvc.perform(get("/admin-api/system/dept/get"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listReturnsFlatList() throws Exception {
        when(deptService.getDeptList(any(DeptListQuery.class)))
                .thenReturn(List.of(dept(105L, 103L, "销售一部")));

        mockMvc.perform(get("/admin-api/system/dept/list").param("name", "销售"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("105"));
    }

    @Test
    void simpleTreeReturnsTreeWithEmptyChildren() throws Exception {
        when(deptService.getDeptTree()).thenReturn(List.of(
                new DeptTreeNode(100L, 0L, "总公司", null, 0, 0, List.of(
                        new DeptTreeNode(103L, 100L, "销售部", Long.MAX_VALUE, 0, 0, List.of())))));

        mockMvc.perform(get("/admin-api/system/dept/simple-tree"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("100"))
                .andExpect(jsonPath("$[0].parentId").value("0"))
                .andExpect(jsonPath("$[0].children[0].id").value("103"))
                .andExpect(jsonPath("$[0].children[0].parentId").value("100"))
                .andExpect(jsonPath("$[0].children[0].leaderUserId").value("9223372036854775807"))
                .andExpect(jsonPath("$[0].children[0].children").isEmpty());
    }
}
