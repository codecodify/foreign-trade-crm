package com.codecodify.crm.core.server;

import com.codecodify.crm.core.composition.support.web.WebErrorResponseHandler;
import com.codecodify.crm.core.modules.system.role.adapter.web.RoleController;
import com.codecodify.crm.core.modules.system.role.application.RoleManagementService;
import com.codecodify.crm.core.modules.system.role.application.dto.AssignDataScopeCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.CreateRoleCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.UpdateRoleCommand;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** MVC 绑定和错误体回归，方法安全和数据库写入由 RolePermissionHttpIT 验证。 */
class RoleWebValidationTest {

    private static final String ROLE_PATH = "/admin-api/system/role";
    private final RoleManagementService service = mock(RoleManagementService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new RoleController(service))
            .setControllerAdvice(new WebErrorResponseHandler()).build();

    @ParameterizedTest
    @ValueSource(strings = {"3.8", "1.9", "-0.2", "1e3", "\"1\"", "true", "[]", "{}", "2147483648"})
    void invalidJsonIntegerReturns400BeforeCallingService(String value) throws Exception {
        mvc.perform(post(ROLE_PATH + "/create").contentType(APPLICATION_JSON)
                        .content("""
                                {"code":"STRICT","name":"角色","sort":%s}
                                """.formatted(value)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
        for (String field : new String[]{"sort", "status"}) {
            String sort = field.equals("sort") ? value : "0";
            String status = field.equals("status") ? value : "0";
            mvc.perform(put(ROLE_PATH + "/update").contentType(APPLICATION_JSON)
                            .content("""
                                    {"id":"7","name":"角色","sort":%s,"status":%s}
                                    """.formatted(sort, status)))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
        }
        verifyNoInteractions(service);
    }

    @Test
    void roleNameLengthIsCheckedAfterRemovingWhitespace() throws Exception {
        String name = "角".repeat(64);
        mvc.perform(post(ROLE_PATH + "/create").contentType(APPLICATION_JSON)
                        .content("""
                                {"code":"STRICT","name":"  %s　","sort":null}
                                """.formatted(name)))
                .andExpect(status().isOk());
        mvc.perform(put(ROLE_PATH + "/update").contentType(APPLICATION_JSON)
                        .content("""
                                {"id":"7","name":"　%s  ","sort":3,"status":1}
                                """.formatted(name)))
                .andExpect(status().isOk());
        verify(service).createRole(new CreateRoleCommand("STRICT", name, 0, null));
        verify(service).updateRole(new UpdateRoleCommand(7L, name, 3, 1, null));
    }

    @Test
    void roleNameLongerThanColumnLimitReturns400() throws Exception {
        String name = "角".repeat(65);
        mvc.perform(post(ROLE_PATH + "/create").contentType(APPLICATION_JSON)
                        .content("""
                                {"code":"STRICT","name":" %s "}
                                """.formatted(name)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
        mvc.perform(put(ROLE_PATH + "/update").contentType(APPLICATION_JSON)
                        .content("""
                                {"id":"7","name":" %s ","sort":0,"status":0}
                                """.formatted(name)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
        verifyNoInteractions(service);
    }

    @Test
    void assignDataScopeDeptOk() throws Exception {
        mvc.perform(put(ROLE_PATH + "/assign-data-scope-dept").contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "roleId": "2",
                                    "dataScope": 2,
                                    "deptIds": ["100", "101"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(service).assignDataScope(new AssignDataScopeCommand(2L, 2, java.util.Set.of(100L, 101L)));
    }

    @Test
    void assignDataScopeDeptRejectsNegativeRoleId() throws Exception {
        mvc.perform(put(ROLE_PATH + "/assign-data-scope-dept").contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "roleId": "-1",
                                    "dataScope": 2,
                                    "deptIds": ["100"]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }
}
