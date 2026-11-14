package com.codecodify.crm.core.modules.system.permission.adapter.api;

import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Optional;

/**
 * 功能权限校验实现：基于当前请求的登录用户信息做纯内存判断，不查库也不跨请求缓存。
 * 会先确认已真实登录且账号无需强制改密，再校验权限或角色集合；匿名访问或传入空参数均返回 false。
 */
@Service
public class PermissionCheckerImpl implements PermissionChecker {

    private final CurrentUserAccessor currentUserAccessor;

    public PermissionCheckerImpl(CurrentUserAccessor currentUserAccessor) {
        this.currentUserAccessor = currentUserAccessor;
    }

    @Override
    public boolean hasPermission(String permission) {
        return currentSnapshot()
                .map(user -> user.permissions().contains(permission))
                .orElse(false);
    }

    @Override
    public boolean hasAnyPermissions(String... permissions) {
        if (permissions == null || permissions.length == 0) {
            return false;
        }
        return currentSnapshot()
                .map(user -> Arrays.stream(permissions).anyMatch(user.permissions()::contains))
                .orElse(false);
    }

    @Override
    public boolean hasRole(String roleCode) {
        return currentSnapshot()
                .map(user -> user.roleCodes().contains(roleCode))
                .orElse(false);
    }

    @Override
    public boolean hasAnyRoles(String... roleCodes) {
        if (roleCodes == null || roleCodes.length == 0) {
            return false;
        }
        return currentSnapshot()
                .map(user -> Arrays.stream(roleCodes).anyMatch(user.roleCodes()::contains))
                .orElse(false);
    }

    /** 读取当前真实登录用户（匿名或待强制改密账号视为无权限）。 */
    private Optional<LoginUser> currentSnapshot() {
        return currentUserAccessor.getCurrentUser()
                .filter(user -> !user.passwordChangeRequired());
    }
}
