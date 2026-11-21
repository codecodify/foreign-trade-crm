package com.codecodify.crm.core.modules.system.role.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptDeleteGuard;
import com.codecodify.crm.core.modules.system.role.application.port.RoleQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 部门删除前置检查（角色自定义数据范围引用）：
 * 若部门已被任意有效角色的自定义数据范围（sys_role_dept）引用，则拦截删除。
 */
@Component
@RequiredArgsConstructor
public class RoleDeptDeleteGuard implements DeptDeleteGuard {

    private final RoleQueryPort queries;

    @Override
    public void checkDeletable(long deptId) {
        if (queries.hasActiveDeptReferenceForUpdate(deptId)) {
            throw new BusinessException(SystemErrorCodes.ROLE_DATA_SCOPE_DEPT_REFERENCED);
        }
    }
}
