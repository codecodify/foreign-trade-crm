package com.codecodify.crm.core.server;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.dept.application.DeptApplicationService;
import com.codecodify.crm.core.server.security.AuthenticatedRequestsFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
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

/** 使用 Server 的真实 MVC、Jackson、Validation 与统一异常处理；不连数据库，完整安全链由 SecurityHttpTest 覆盖。 */
@SpringBootTest(classes = CoreApplication.class, properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:1/dept_web_contract?connectTimeout=250",
        "spring.datasource.username=contract-check", "spring.datasource.password=contract-check",
        "spring.flyway.enabled=false"})
class DeptWebErrorResponseTest {

    @Autowired
    WebApplicationContext context;
    @MockitoBean
    DeptApplicationService deptService;
    MockMvc mvc;

    @BeforeEach
    void setup() {
        // 注入全权限测试身份以通过方法级鉴权、直接验证控制器错误响应格式。
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(new AuthenticatedRequestsFilter()).build();
    }

    @Test
    void malformedAndMissingJsonBodiesHaveAControlledErrorBody() throws Exception {
        for (String body : new String[]{"{", "", "{\"id\":", "{\"password\":\"private-sentinel\",\"id\":}"}) {
            mvc.perform(put("/admin-api/system/dept/update").contentType(APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(400))
                    .andExpect(jsonPath("$.message").value("请求体格式错误"));
        }
        verify(deptService, never()).updateDept(any());
    }

    @Test
    void createRejectsWrongIdTypesAndOverflowWithTheSameErrorContract() throws Exception {
        for (String token : new String[]{"{}", "[]", "true", "1.1", "1e3", "\"1e3\"", "\" 100\"",
                "\"9223372036854775808\"", "9223372036854775808"}) {
            mvc.perform(post("/admin-api/system/dept/create").contentType(APPLICATION_JSON)
                            .content("{\"name\":\"部门\",\"parentId\":" + token + "}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(400))
                    .andExpect(jsonPath("$.message").value("请求体格式错误"));
        }
        verify(deptService, never()).createDept(any());
    }

    @Test
    void createAndUpdateRejectTheSameNonIntegerTokensWithControlledErrors() throws Exception {
        for (String field : new String[]{"sort", "status"}) {
            for (String token : new String[]{"3.7", "1.0", "1e0", "\"1\"", "\"\"", "true", "{}", "[]",
                    "2147483648", "-2147483649"}) {
                mvc.perform(post("/admin-api/system/dept/create").contentType(APPLICATION_JSON)
                                .content("{\"name\":\"部门\",\"parentId\":100,\"" + field + "\":" + token + "}"))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.code").value(400))
                        .andExpect(jsonPath("$.message").value("请求体格式错误"));
                mvc.perform(put("/admin-api/system/dept/update").contentType(APPLICATION_JSON)
                                .content("{\"id\":105,\"" + field + "\":" + token + "}"))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.code").value(400))
                        .andExpect(jsonPath("$.message").value(field + " 必须是整数"));
            }
        }
        verify(deptService, never()).createDept(any());
        verify(deptService, never()).updateDept(any());
    }

    @Test
    void beanValidationErrorsKeepTheUnifiedErrorContract() throws Exception {
        mvc.perform(post("/admin-api/system/dept/create").contentType(APPLICATION_JSON)
                        .content("{\"name\":\"\",\"parentId\":\"100\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").isString());
        verify(deptService, never()).createDept(any());
    }

    @Test
    void updateBinderValidationHasAControlledErrorContract() throws Exception {
        mvc.perform(put("/admin-api/system/dept/update").contentType(APPLICATION_JSON)
                        .content("{\"id\":\"1e3\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.message").value("id 必须是非负十进制 long 整数"));
    }

    @Test
    void queryIdsUseTheSameStrictDecimalRules() throws Exception {
        for (String id : new String[]{"+105", " 105", "1e3", "-1", "9223372036854775808"}) {
            mvc.perform(get("/admin-api/system/dept/get").param("id", id))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400))
                    .andExpect(jsonPath("$.message").value("id 必须是非负十进制 long 整数"));
            mvc.perform(delete("/admin-api/system/dept/delete").param("id", id))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
        }
        verify(deptService, never()).getDept(anyLong());
        verify(deptService, never()).deleteDept(anyLong());
    }

    @Test
    void businessErrorsKeepTheirExistingCodeAndMessage() throws Exception {
        when(deptService.updateDept(any())).thenThrow(new BusinessException(SystemErrorCodes.DEPT_NOT_FOUND));
        mvc.perform(put("/admin-api/system/dept/update").contentType(APPLICATION_JSON).content("{\"id\":\"105\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(SystemErrorCodes.DEPT_NOT_FOUND.code()))
                .andExpect(jsonPath("$.message").value(SystemErrorCodes.DEPT_NOT_FOUND.message()));
    }

    @Test
    void largeIdResponseRoundTripsThroughTheActualHttpStack() throws Exception {
        when(deptService.createDept(any())).thenReturn(9007199254740993L);
        when(deptService.updateDept(any())).thenReturn(true);
        mvc.perform(post("/admin-api/system/dept/create").contentType(APPLICATION_JSON)
                        .content("{\"name\":\"大 ID\",\"parentId\":\"100\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.id").value("9007199254740993"));
        mvc.perform(put("/admin-api/system/dept/update").contentType(APPLICATION_JSON)
                        .content("{\"id\":\"9007199254740993\",\"leaderUserId\":null}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));
        verify(deptService).updateDept(org.mockito.ArgumentMatchers.argThat(command -> command.id() == 9007199254740993L
                && command.leaderUserId().supplied() && command.leaderUserId().value() == null));
    }
}
