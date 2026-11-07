package com.codecodify.crm.core.modules.system.permission.adapter.api;

import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Optional;

/**
 * 功能权限判断实现：对本次请求的登录身份快照做纯内存判断，不查库、不跨请求缓存。
 * 先确认真实登录且账号非待改密状态，再判断权限/角色集合；匿名、空参数集合返回 false，
 * 不把框架匿名身份当作有效员工。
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

    /** 当前真实登录快照；匿名或待改密身份不参与功能权限判断。 */
    private Optional<LoginUser> currentSnapshot() {
        return currentUserAccessor.getCurrentUser()
                .filter(user -> !user.passwordChangeRequired());
    }
}
