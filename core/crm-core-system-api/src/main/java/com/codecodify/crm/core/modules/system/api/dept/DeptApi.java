package com.codecodify.crm.core.modules.system.api.dept;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 跨模块的部门组织事实查询契约，ID 保持 Java long/Long，不携带 HTTP 或持久化类型。
 * 所有查询排除已删除部门，保留禁用部门；结果不代表调用方具有权限、可分配人员，
 * 也不替代引用登记/删除的事务锁协议。负责人 ID 只表示已登记的组织事实，不保证用户当前有效。
 */
public interface DeptApi {

    /** 查询部门快照；部门不存在或已删除时返回空。 */
    Optional<DeptDto> getDept(long id);

    /**
     * 批量查询不可变快照；null/空集合返回不可变空列表，缺失或已删除记录被跳过。
     * 不承诺结果与入参顺序或重复次数对应。
     */
    List<DeptDto> getDepts(Collection<Long> ids);

    /** 返回有效起点自身及未删除后代的不可变 ID 快照；起点不存在或已删除时为空。 */
    Set<Long> getChildDeptIds(long id);

    /** 查询已登记的负责人；部门缺失、已删除或未指定负责人时返回空。 */
    Optional<Long> getDeptLeaderId(long deptId);

    /**
     * 校验所有不同 ID 对应的部门存在且未删除，禁用部门仍通过；null/空集合无校验目标。
     * @throws com.codecodify.crm.core.common.error.BusinessException 任一部门缺失或已删除
     */
    void validateDeptsExist(Collection<Long> ids);
}
