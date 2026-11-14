package com.codecodify.crm.core.modules.system.security;

import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import org.springframework.stereotype.Component;

/**
 * 方法安全统一表达式 Bean（名为 permission），委托 {@link PermissionChecker}
 * 对当前请求用户权限做判断。本 Bean 为无状态单例，每次调用实时读取当前登录上下文；
 * 未登录拦截仍由安全过滤链负责，表达式不会自行放宽登录要求。
 */
@Component("permission")
public class PermissionExpression {

    private final PermissionChecker permissionChecker;

    public PermissionExpression(PermissionChecker permissionChecker) {
        this.permissionChecker = permissionChecker;
    }

    public boolean hasPermission(String permission) {
        return permissionChecker.hasPermission(permission);
    }

    public boolean hasAnyPermissions(String... permissions) {
        return permissionChecker.hasAnyPermissions(permissions);
    }

    public boolean hasRole(String roleCode) {
        return permissionChecker.hasRole(roleCode);
    }

    public boolean hasAnyRoles(String... roleCodes) {
        return permissionChecker.hasAnyRoles(roleCodes);
    }
}
