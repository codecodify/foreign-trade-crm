package com.codecodify.crm.core.server;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 同一枚员工 Token 先无权查部门，授权后只能查询，撤权后查询回到 403。
 * 通过专用初始化器在 Flyway 前创建本次 HTTP 测试的独立库。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = "crm.system.security.admin-initial-password=Admin@Init1")
@ActiveProfiles("mysql-it")
@ContextConfiguration(initializers = RoleHttpItDatabaseBoundary.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RolePermissionHttpIT {

    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired ConfigurableEnvironment environment;
    private MockMvc mvc;
    private String admin;

    @BeforeAll
    void prepareAdministrator() throws Exception {
        Filter securityChain = context.getBean("springSecurityFilterChain", Filter.class);
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityChain).build();
        String firstAdmin = login("admin", "Admin@Init1");
        mvc.perform(put("/admin-api/system/user/update-password")
                        .header("Authorization", "Bearer " + firstAdmin)
                        .contentType(APPLICATION_JSON)
                        .content("{\"oldPassword\":\"Admin@Init1\",\"newPassword\":\"Admin@Init2\"}"))
                .andExpect(status().isOk());
        admin = login("admin", "Admin@Init2");
    }

    @Test
    void sameEmployeeTokenGainsDeptQueryThenLosesIt() throws Exception {
        String created = mvc.perform(post("/admin-api/system/user/create")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(APPLICATION_JSON)
                        .content("{\"username\":\"http-staff\",\"password\":\"secret1\",\"nickname\":\"HTTP员工\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String employee = login("http-staff", JsonPath.read(created, "$.password"));
        mvc.perform(get("/admin-api/system/dept/list").header("Authorization", "Bearer " + employee))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(403));

        String roleJson = mvc.perform(post("/admin-api/system/role/create")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(APPLICATION_JSON)
                        .content("{\"code\":\"HTTP_STAFF\",\"name\":\"HTTP员工角色\",\"sort\":0}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String roleId = JsonPath.read(roleJson, "$.id");
        mvc.perform(put("/admin-api/system/role/assign-menu")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(APPLICATION_JSON)
                        .content("{\"roleId\":\"" + roleId + "\",\"expectedMenuIds\":[],\"menuIds\":[\"7\"]}"))
                .andExpect(status().isOk());
        String userId = JsonPath.read(created, "$.id");
        mvc.perform(put("/admin-api/system/permission/assign-user-role")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(APPLICATION_JSON)
                        .content("{\"userId\":\"" + userId + "\",\"expectedRoleIds\":[],\"roleIds\":[\"" + roleId + "\"]}"))
                .andExpect(status().isOk());

        String deptName = jdbcTemplate.queryForObject("SELECT name FROM sys_dept WHERE id=100", String.class);
        mvc.perform(get("/admin-api/system/dept/list").header("Authorization", "Bearer " + employee))
                .andExpect(status().isOk());
        mvc.perform(put("/admin-api/system/dept/update")
                        .header("Authorization", "Bearer " + employee)
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"100\",\"name\":\"不应改名\"}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(403));
        assertThat(jdbcTemplate.queryForObject("SELECT name FROM sys_dept WHERE id=100", String.class)).isEqualTo(deptName);
        mvc.perform(get("/admin-api/system/permission/get-login-user-permissions")
                        .header("Authorization", "Bearer " + employee))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions[0]").value("system:dept:query"))
                .andExpect(jsonPath("$.permissions[1]").doesNotExist());

        mvc.perform(put("/admin-api/system/permission/assign-user-role")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(APPLICATION_JSON)
                        .content("{\"userId\":\"" + userId + "\",\"expectedRoleIds\":[\"" + roleId + "\"],\"roleIds\":[]}"))
                .andExpect(status().isOk());
        mvc.perform(get("/admin-api/system/dept/list").header("Authorization", "Bearer " + employee))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(403));
        mvc.perform(get("/admin-api/system/user/simple-list").header("Authorization", "Bearer " + employee))
                .andExpect(status().isOk());
    }

    @Test
    void roleAndUserPagesEnforceTheSameLimit() throws Exception {
        jdbcTemplate.batchUpdate("""
                INSERT INTO sys_role (id, code, name) VALUES (?, ?, 'http-page-fixture')
                """, IntStream.rangeClosed(1, 101)
                .mapToObj(number -> new Object[]{80_000L + number, "HTTP_PAGE_" + number}).toList());
        jdbcTemplate.batchUpdate("""
                INSERT INTO sys_user (id, username, password, nickname) VALUES (?, ?, 'fixture', 'http-page-fixture')
                """, IntStream.rangeClosed(1, 101)
                .mapToObj(number -> new Object[]{80_000L + number, "http-page-user-" + number}).toList());
        for (String resource : new String[]{"role", "user"}) {
            String path = "/admin-api/system/" + resource + "/page";
            mvc.perform(get(path).param("keyword", "http-page-fixture")
                            .header("Authorization", "Bearer " + admin))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.list.length()").value(10));
            mvc.perform(get(path).param("keyword", "http-page-fixture").param("pageSize", "500")
                            .header("Authorization", "Bearer " + admin))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(101))
                    .andExpect(jsonPath("$.list.length()").value(100));
            mvc.perform(get(path).param("keyword", "http-page-fixture").param("pageSize", "500").param("pageNo", "2")
                            .header("Authorization", "Bearer " + admin))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.list.length()").value(1));
        }
    }

    @Test
    void roleHttpBoundaryRefusesAnExistingDatabase() {
        String database = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);
        assertThat(database).startsWith("crm_role_it_");
        try (var retry = new GenericApplicationContext()) {
            retry.setEnvironment(environment);
            assertThatThrownBy(() -> new RoleHttpItDatabaseBoundary().initialize(retry))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("无法新建角色 HTTP 专用测试库 " + database);
        }
    }

    private String login(String username, String password) throws Exception {
        String body = mvc.perform(post("/admin-api/system/auth/login")
                        .contentType(APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }
}
