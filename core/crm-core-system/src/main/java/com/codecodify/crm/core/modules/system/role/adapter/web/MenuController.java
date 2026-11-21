package com.codecodify.crm.core.modules.system.role.adapter.web;

import com.codecodify.crm.core.modules.system.role.adapter.web.request.MenuCreateRequest;
import com.codecodify.crm.core.modules.system.role.adapter.web.request.MenuUpdateRequest;
import com.codecodify.crm.core.modules.system.role.adapter.web.response.MenuResponse;
import com.codecodify.crm.core.modules.system.role.application.RoleManagementService;
import com.codecodify.crm.core.modules.system.support.web.binding.HttpIds;
import com.codecodify.crm.core.modules.system.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.system.support.web.response.MutationResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 菜单管理 HTTP 接口。写操作同时要求有效 BOSS 角色与对应权限串。
 */
@RestController
@RequestMapping("/admin-api/system/menu")
@RequiredArgsConstructor
public class MenuController {

    private final RoleManagementService roleManagement;

    @GetMapping("/list")
    @PreAuthorize("@permission.hasPermission('system:menu:query')")
    public List<MenuResponse> list() {
        return roleManagement.listMenus().stream().map(MenuResponse::from).toList();
    }

    @PostMapping("/create")
    @PreAuthorize("@permission.hasRole('BOSS') and @permission.hasPermission('system:menu:create')")
    public IdResponse create(@Valid @RequestBody MenuCreateRequest request) {
        return IdResponse.of(roleManagement.createMenu(request.toCommand()));
    }

    @PutMapping("/update")
    @PreAuthorize("@permission.hasRole('BOSS') and @permission.hasPermission('system:menu:update')")
    public MutationResponse update(@Valid @RequestBody MenuUpdateRequest request) {
        roleManagement.updateMenu(request.toCommand());
        return MutationResponse.OK;
    }

    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasRole('BOSS') and @permission.hasPermission('system:menu:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        roleManagement.deleteMenu(HttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }
}
