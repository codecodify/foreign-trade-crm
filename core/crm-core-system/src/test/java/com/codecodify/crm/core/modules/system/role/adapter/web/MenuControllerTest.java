package com.codecodify.crm.core.modules.system.role.adapter.web;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.system.role.application.RoleManagementService;
import com.codecodify.crm.core.modules.system.role.application.dto.CreateMenuCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.MenuView;
import com.codecodify.crm.core.modules.system.role.application.dto.UpdateMenuCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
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
 * 菜单管理 HTTP 控制器单元测试。
 */
class MenuControllerTest {

    private static final String BASE = "/admin-api/system/menu";

    private RoleManagementService roleManagement;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        roleManagement = mock(RoleManagementService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new MenuController(roleManagement))
                .setValidator(validator)
                .build();
    }

    @Test
    void listMenusReturnsAll() throws Exception {
        when(roleManagement.listMenus()).thenReturn(List.of(
                new MenuView(1L, 0L, "系统管理", 1, null, 1, 0),
                new MenuView(2L, 1L, "用户管理", 2, "system:user:query", 1, 0)
        ));

        mockMvc.perform(get(BASE + "/list"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value("1"))
                .andExpect(jsonPath("$[0].name").value("系统管理"))
                .andExpect(jsonPath("$[1].id").value("2"))
                .andExpect(jsonPath("$[1].perms").value("system:user:query"));
    }

    @Test
    void createMenuOk() throws Exception {
        when(roleManagement.createMenu(any())).thenReturn(100L);

        mockMvc.perform(post(BASE + "/create")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "parentId": "0",
                                    "name": "客户管理",
                                    "type": 1,
                                    "path": "/customer",
                                    "icon": "team",
                                    "sort": 1,
                                    "status": 0
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("100"));

        ArgumentCaptor<CreateMenuCommand> captor = ArgumentCaptor.forClass(CreateMenuCommand.class);
        verify(roleManagement).createMenu(captor.capture());
        CreateMenuCommand cmd = captor.getValue();
        assertThat(cmd.parentId()).isEqualTo(0L);
        assertThat(cmd.name()).isEqualTo("客户管理");
        assertThat(cmd.type()).isEqualTo(1);
    }

    @Test
    void createMenuRejectsBlankName() throws Exception {
        mockMvc.perform(post(BASE + "/create")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "parentId": "0",
                                    "name": "   ",
                                    "type": 1
                                }
                                """))
                .andExpect(status().isBadRequest());
        verify(roleManagement, never()).createMenu(any());
    }

    @Test
    void createMenuRejectsButtonWithoutPerms() {
        assertThatThrownBy(() -> mockMvc.perform(post(BASE + "/create")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "parentId": "16",
                                    "name": "新增按钮",
                                    "type": 3,
                                    "perms": "   "
                                }
                                """)))
                .rootCause()
                .isInstanceOfSatisfying(InvalidParameterException.class,
                        ex -> assertThat(ex.getMessage()).contains("perms"));
        verify(roleManagement, never()).createMenu(any());
    }

    @Test
    void updateMenuOk() throws Exception {
        mockMvc.perform(put(BASE + "/update")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "id": "100",
                                    "parentId": "0",
                                    "name": "客户管理更新",
                                    "type": 1,
                                    "sort": 2,
                                    "status": 0
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        ArgumentCaptor<UpdateMenuCommand> captor = ArgumentCaptor.forClass(UpdateMenuCommand.class);
        verify(roleManagement).updateMenu(captor.capture());
        UpdateMenuCommand cmd = captor.getValue();
        assertThat(cmd.id()).isEqualTo(100L);
        assertThat(cmd.name()).isEqualTo("客户管理更新");
        assertThat(cmd.sort()).isEqualTo(2);
    }

    @Test
    void updateMenuRejectsMissingId() throws Exception {
        mockMvc.perform(put(BASE + "/update")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "无ID菜单",
                                    "type": 1,
                                    "sort": 0,
                                    "status": 0
                                }
                                """))
                .andExpect(status().isBadRequest());
        verify(roleManagement, never()).updateMenu(any());
    }

    @Test
    void deleteMenuOk() throws Exception {
        mockMvc.perform(delete(BASE + "/delete").param("id", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(roleManagement).deleteMenu(100L);
    }

    @Test
    void deleteMenuRejectsNegativeId() {
        assertThatThrownBy(() -> mockMvc.perform(delete(BASE + "/delete").param("id", "-1")))
                .rootCause()
                .isInstanceOfSatisfying(InvalidParameterException.class,
                        ex -> assertThat(ex.getMessage()).contains("id"));
        verify(roleManagement, never()).deleteMenu(anyLong());
    }
}
