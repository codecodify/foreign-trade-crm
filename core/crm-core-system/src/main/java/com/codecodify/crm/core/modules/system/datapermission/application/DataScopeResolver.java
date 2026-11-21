package com.codecodify.crm.core.modules.system.datapermission.application;

import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.datapermission.application.dto.ResolvedDataScope;
import com.codecodify.crm.core.modules.system.role.application.RolePermissionService;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleScopeGrant;
import com.codecodify.crm.core.modules.system.support.status.EnableStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 数据范围解析服务：仅合并当前登录人拥有目标功能权限的有效角色范围并集。
 * <p>不按枚举数字大小简单取最小，也不跨功能权限借用其它角色的全公司范围。
 */
@Service
@RequiredArgsConstructor
public class DataScopeResolver {

    /** 全部数据权限。 */
    public static final int SCOPE_ALL = 1;
    /** 指定自定义部门集合权限。 */
    public static final int SCOPE_DEPT_CUSTOM = 2;
    /** 仅本部门（且启用）数据权限。 */
    public static final int SCOPE_DEPT_ONLY = 3;
    /** 本部门及所有未删除子孙部门数据权限。 */
    public static final int SCOPE_DEPT_AND_CHILD = 4;
    /** 仅本人负责数据权限。 */
    public static final int SCOPE_SELF = 5;

    private final RolePermissionService rolePermissionService;
    private final DeptApi deptApi;

    /**
     * 解析当前用户在执行指定功能权限时的有效数据范围。
     * <p>未登录、待修改初始密码、不具备功能权限、或库内已无授予该权限的有效角色时均返回拒绝结果。
     */
    public ResolvedDataScope resolve(LoginUser user, String requiredPermission) {
        if (user == null || user.passwordChangeRequired()
                || requiredPermission == null || requiredPermission.isBlank()) {
            return ResolvedDataScope.denied(user == null ? 0L : user.id());
        }
        String permission = requiredPermission.trim();
        if (!user.permissions().contains(permission)) {
            return ResolvedDataScope.denied(user.id());
        }
        List<RoleScopeGrant> grants = rolePermissionService.findEffectiveRolesGranting(user.id(), permission);
        if (grants.isEmpty()) {
            return ResolvedDataScope.denied(user.id());
        }
        for (RoleScopeGrant grant : grants) {
            if (grant.dataScope() == SCOPE_ALL) {
                return new ResolvedDataScope(true, true, Set.of(), user.id());
            }
        }

        Set<Long> customRoleIds = new LinkedHashSet<>();
        boolean includeDeptOnly = false;
        boolean includeDeptAndChild = false;
        for (RoleScopeGrant grant : grants) {
            switch (grant.dataScope()) {
                case SCOPE_DEPT_CUSTOM -> customRoleIds.add(grant.id());
                case SCOPE_DEPT_ONLY -> includeDeptOnly = true;
                case SCOPE_DEPT_AND_CHILD -> includeDeptAndChild = true;
                case SCOPE_SELF -> {
                    // SELF（仅本人）由 SQL owner_user_id 条件及单条记录 ownerUserId 比较统一放行。
                }
                default -> throw new IllegalStateException("不支持的角色数据范围值：" + grant.dataScope());
            }
        }

        Set<Long> deptIds = new LinkedHashSet<>();
        if (!customRoleIds.isEmpty()) {
            // 自定义部门范围保留非删除的关联部门（含历史停用部门），但过滤已逻辑删除的部门。
            Set<Long> rawCustomDeptIds = rolePermissionService.findRoleDeptIds(customRoleIds);
            if (!rawCustomDeptIds.isEmpty()) {
                for (DeptDto dept : deptApi.getDepts(rawCustomDeptIds)) {
                    deptIds.add(dept.id());
                }
            }
        }
        if (user.deptId() != null) {
            if (includeDeptOnly) {
                deptApi.getDept(user.deptId())
                        .filter(dept -> EnableStatus.isEnabled(dept.status()))
                        .ifPresent(dept -> deptIds.add(dept.id()));
            }
            if (includeDeptAndChild) {
                deptIds.addAll(deptApi.getChildDeptIds(user.deptId()));
            }
        }
        return new ResolvedDataScope(true, false, deptIds, user.id());
    }
}
