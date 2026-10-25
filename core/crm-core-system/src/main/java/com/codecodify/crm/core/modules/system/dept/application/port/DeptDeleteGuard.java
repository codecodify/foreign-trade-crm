package com.codecodify.crm.core.modules.system.dept.application.port;

import com.codecodify.crm.core.common.error.BusinessException;

/**
 * System 内部的部门删除保护契约。02（启用用户引用）与 05（角色范围引用）实现后各自注册实现 Bean，
 * 并使用本域错误码抛出 {@link BusinessException}；不得借用“部门不存在”隐藏引用冲突。
 * 实现方须遵循与 DeptApplicationService 相同的锁顺序：先锁部门行再用当前读检查引用，
 * 不能用已有 REPEATABLE READ 事务的旧快照判断无引用。
 * 独立 Maven 业务模块不得依赖本接口；需要跨模块保护时另行设计 System API 契约与引用锁协议。
 */
public interface DeptDeleteGuard {

    /** 校验部门是否允许删除，不允许时抛出业务异常。 */
    void checkDeletable(long deptId);
}
