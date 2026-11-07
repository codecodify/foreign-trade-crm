package com.codecodify.crm.core.modules.system.role.adapter.api;

import com.codecodify.crm.core.modules.system.api.role.RoleApi;
import com.codecodify.crm.core.modules.system.role.application.RolePermissionService;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Set;

/** 角色公开 API 适配；返回启用且有效授权的角色事实，对外集合保证不可变快照。 */
@Service
public class RoleApiImpl implements RoleApi {

    private final RolePermissionService rolePermissionService;

    public RoleApiImpl(RolePermissionService rolePermissionService) {
        this.rolePermissionService = rolePermissionService;
    }

    @Override
    public Set<String> getRoleCodesByUserId(long userId) {
        return Set.copyOf(rolePermissionService.getEnabledRoleCodes(userId));
    }

    @Override
    public void validateRolesExist(Collection<Long> ids) {
        rolePermissionService.validateRolesExist(ids);
    }
}
