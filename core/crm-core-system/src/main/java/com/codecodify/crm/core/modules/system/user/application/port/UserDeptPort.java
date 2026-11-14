package com.codecodify.crm.core.modules.system.user.application.port;

import com.codecodify.crm.core.modules.system.user.application.dto.DeptFact;

import java.util.Optional;

/**
 * 用户管理联动部门的端口，由部门持久化适配器实现。对 sys_dept 行加行锁，
 * 与部门变更保持“先锁部门、再锁用户”的加锁顺序。
 */
public interface UserDeptPort {

    /** 加行锁查询未删除部门的状态；部门不存在或已删除时返回空。 */
    Optional<DeptFact> lockDeptForUpdate(long deptId);

    /**
     * 检查用户是否仍担任某个未删除部门的负责人（会锁定命中的部门行）。
     * 用于删除用户前的引用保护，锁顺序为先锁部门行、再锁用户行。
     */
    boolean hasLeaderReferenceForUpdate(long userId);
}
