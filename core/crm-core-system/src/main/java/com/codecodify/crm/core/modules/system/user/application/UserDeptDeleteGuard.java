package com.codecodify.crm.core.modules.system.user.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptDeleteGuard;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import org.springframework.stereotype.Service;

/**
 * 部门删除守卫的用户引用实现：部门下仍存在启用用户时以用户域错误码拒绝删除，
 * 已禁用或已删除用户不阻塞。遵循 dept 的锁顺序——调用时部门行已锁定，
 * 本实现以有界当前读检查用户引用，不使用 RR 旧快照。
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
