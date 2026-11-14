package com.codecodify.crm.core.modules.system.permission.adapter.web;

import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.permission.adapter.web.request.PermissionAssignUserRoleRequest;
import com.codecodify.crm.core.modules.system.permission.adapter.web.response.LoginUserPermissionsResponse;
import com.codecodify.crm.core.modules.system.permission.adapter.web.response.UserRolesResponse;
import com.codecodify.crm.core.modules.system.role.application.UserRoleService;
import com.codecodify.crm.core.modules.system.support.web.binding.HttpIds;
import com.codecodify.crm.core.modules.system.support.web.response.MutationResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户授权与当前权限 HTTP 接口。分配接口同时要求持有 BOSS 角色与对应权限；
 * 查询当前权限接口仅读取本次登录的用户信息，不接受目标用户 ID，受登录与强制改密拦截器约束。
 */
@RestController
@RequestMapping("/admin-api/system/permission")
public class PermissionController {

    private final UserRoleService userRoleService;
    private final CurrentUserAccessor currentUserAccessor;

    public PermissionController(UserRoleService userRoleService, CurrentUserAccessor currentUserAccessor) {
        this.userRoleService = userRoleService;
        this.currentUserAccessor = currentUserAccessor;
    }

    @GetMapping("/list-user-roles")
    @PreAuthorize("@permission.hasRole('BOSS') and @permission.hasPermission('system:permission:assign-user-role')")
    public UserRolesResponse listUserRoles(@RequestParam("userId") String userId) {
        long id = HttpIds.parsePositive(userId, "userId");
        return UserRolesResponse.of(id, userRoleService.listUserRoles(id));
    }

    @PutMapping("/assign-user-role")
    @PreAuthorize("@permission.hasRole('BOSS') and @permission.hasPermission('system:permission:assign-user-role')")
    public MutationResponse assignUserRole(@Valid @RequestBody PermissionAssignUserRoleRequest request) {
        userRoleService.assignUserRole(request.toCommand());
        return MutationResponse.OK;
    }

    @GetMapping("/get-login-user-permissions")
    public LoginUserPermissionsResponse loginUserPermissions() {
        LoginUser user = currentUserAccessor.requireLogin();
        List<String> permissions = user.permissions().stream().sorted().toList();
        return new LoginUserPermissionsResponse(permissions);
    }
}
