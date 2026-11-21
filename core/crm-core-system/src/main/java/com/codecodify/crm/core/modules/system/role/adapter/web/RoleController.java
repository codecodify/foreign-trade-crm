package com.codecodify.crm.core.modules.system.role.adapter.web;

import com.codecodify.crm.core.modules.system.role.adapter.web.request.RoleAssignDataScopeRequest;
import com.codecodify.crm.core.modules.system.role.adapter.web.request.RoleAssignMenuRequest;
import com.codecodify.crm.core.modules.system.role.adapter.web.request.RoleCreateRequest;
import com.codecodify.crm.core.modules.system.role.adapter.web.request.RolePageRequest;
import com.codecodify.crm.core.modules.system.role.adapter.web.request.RoleUpdateRequest;
import com.codecodify.crm.core.modules.system.role.adapter.web.response.RoleDetailResponse;
import com.codecodify.crm.core.modules.system.role.adapter.web.response.RolePageResponse;
import com.codecodify.crm.core.modules.system.role.adapter.web.response.RoleResponse;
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
 * 角色管理与只读菜单 HTTP 接口。写操作同时要求有效 BOSS 角色与对应权限串；
 * 仅登录（无额外权限串）的接口不标注权限注解，仍受请求链登录与待改密守卫约束。
 */
@RestController
@RequestMapping("/admin-api/system")
@RequiredArgsConstructor
public class RoleController {

    private final RoleManagementService roleManagement;

    @GetMapping("/role/page")
    @PreAuthorize("@permission.hasPermission('system:role:query')")
    public RolePageResponse page(RolePageRequest request) {
        var page = roleManagement.getRolePage(request == null ? new RolePageRequest(null, null, null, null).toQuery()
                : request.toQuery());
        List<RoleResponse> list = page.items().stream().map(RoleResponse::from).toList();
        return new RolePageResponse(page.total(), list);
    }

    @GetMapping("/role/get")
    @PreAuthorize("@permission.hasPermission('system:role:query')")
    public RoleDetailResponse get(@RequestParam("id") String id) {
        return RoleDetailResponse.from(roleManagement.getRole(HttpIds.parsePositive(id, "id")));
    }

    @PostMapping("/role/create")
    @PreAuthorize("@permission.hasRole('BOSS') and @permission.hasPermission('system:role:create')")
    public IdResponse create(@Valid @RequestBody RoleCreateRequest request) {
        return IdResponse.of(roleManagement.createRole(request.toCommand()));
    }

    @PutMapping("/role/update")
    @PreAuthorize("@permission.hasRole('BOSS') and @permission.hasPermission('system:role:update')")
    public MutationResponse update(@Valid @RequestBody RoleUpdateRequest request) {
        roleManagement.updateRole(request.toCommand());
        return MutationResponse.OK;
    }

    @DeleteMapping("/role/delete")
    @PreAuthorize("@permission.hasRole('BOSS') and @permission.hasPermission('system:role:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        roleManagement.deleteRole(HttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }

    @PutMapping("/role/assign-menu")
    @PreAuthorize("@permission.hasRole('BOSS') and @permission.hasPermission('system:role:assign-menu')")
    public MutationResponse assignMenu(@Valid @RequestBody RoleAssignMenuRequest request) {
        roleManagement.assignMenu(request.toCommand());
        return MutationResponse.OK;
    }

    @PutMapping("/role/assign-data-scope-dept")
    @PreAuthorize("@permission.hasRole('BOSS') and @permission.hasPermission('system:role:update')")
    public MutationResponse assignDataScope(@Valid @RequestBody RoleAssignDataScopeRequest request) {
        roleManagement.assignDataScope(request.toCommand());
        return MutationResponse.OK;
    }
}
