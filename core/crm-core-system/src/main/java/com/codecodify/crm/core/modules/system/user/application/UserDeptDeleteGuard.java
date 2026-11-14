package com.codecodify.crm.core.modules.system.user.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptDeleteGuard;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import org.springframework.stereotype.Service;

/**
 * 部门删除前置检查（用户引用）：若部门下仍有启用用户则拦截删除（已禁用或已删除用户不拦截）。
 * 调用前部门行已被锁定，这里通过加行锁实时查询，避免读取外层 REPEATABLE READ 事务的旧数据。
 */
@Service
public class UserDeptDeleteGuard implements DeptDeleteGuard {

    /** 用户只读端口。 */
    private final UserQueryPort queries;

    public UserDeptDeleteGuard(UserQueryPort queries) {
        this.queries = queries;
    }

    /** 存在启用用户挂靠本部门时拒绝删除。 */
    @Override
    public void checkDeletable(long deptId) {
        if (queries.hasEnabledUserInDeptForUpdate(deptId)) {
            throw new BusinessException(SystemErrorCodes.USER_DEPT_HAS_ENABLED_USERS);
        }
    }
}
