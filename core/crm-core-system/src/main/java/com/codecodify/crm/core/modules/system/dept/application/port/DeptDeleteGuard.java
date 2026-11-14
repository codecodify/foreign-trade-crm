package com.codecodify.crm.core.modules.system.dept.application.port;

import com.codecodify.crm.core.common.error.BusinessException;

/**
 * System 模块内部的部门删除前置检查扩展点（如检查启用用户引用、角色数据范围引用）。
 * 实现方需在锁定部门行之后实时查询关联数据，不要依赖外层 REPEATABLE READ 事务的旧视图；
 * 若存在引用冲突，应使用各自子域的错误码抛出 {@link BusinessException}。
 * 其他独立业务模块不应直接依赖此内部接口。
 */
public interface DeptDeleteGuard {

    /** 校验部门是否允许删除，不允许时抛出业务异常。 */
    void checkDeletable(long deptId);
}
