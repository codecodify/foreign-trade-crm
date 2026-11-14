package com.codecodify.crm.core.modules.system.auth.application;

import com.codecodify.crm.core.modules.system.auth.application.port.InitialAdminGuard;
import com.codecodify.crm.core.modules.system.role.application.port.RoleQueryPort;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import org.springframework.stereotype.Component;

/**
 * 初始管理员识别：登录名为 admin 且持有有效 BOSS 绑定。账号比较沿用用户表的账号规则，
 * 不写死用户 ID。用于保护初始管理员不被禁用、删除或解除 BOSS 绑定。
 */
@Component
public class SecurityInitialAdminGuard implements InitialAdminGuard {

    private final UserQueryPort userQueries;
    private final RoleQueryPort roleQueries;

    public SecurityInitialAdminGuard(UserQueryPort userQueries, RoleQueryPort roleQueries) {
        this.userQueries = userQueries;
        this.roleQueries = roleQueries;
    }

    @Override
    public boolean isInitialAdmin(long userId) {
        return userQueries.matchesActiveUsernameForUpdate(userId, ADMIN_USERNAME)
                && roleQueries.hasActiveBossBindingForUpdate(userId);
    }
}
