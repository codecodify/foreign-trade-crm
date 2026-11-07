package com.codecodify.crm.core.modules.system.security;

import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import org.springframework.stereotype.Component;

/**
 * 方法安全统一表达式 Bean（名为 permission），委托 {@link PermissionChecker}
 * 对本次请求快照做判断。单例、不保存用户结果或请求上下文，按调用读取当前身份；
 * 请求登录兜底由安全链保证，表达式不自行放宽登录要求。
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
