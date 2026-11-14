package com.codecodify.crm.core.modules.system.api.dept;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 跨模块部门查询接口。所有查询都会过滤已删除部门，但保留禁用状态的部门；
 * 查询结果仅反映部门当前档案，不代表调用方拥有操作权限，涉及引用校验或删除时仍需按事务顺序加锁。
 * 返回的负责人 ID 也不保证对应用户当前仍处于启用状态。
 */
public interface DeptApi {

    /** 查询部门信息；不存在或已删除时返回空。 */
    Optional<DeptDto> getDept(long id);

    /**
     * 批量查询部门信息；入参为 null 或空集合时返回空列表，不存在或已删除的记录会被跳过。
     * 返回顺序不保证与入参一致。
     */
    List<DeptDto> getDepts(Collection<Long> ids);

    /** 返回起点部门自身及其所有未删除子孙部门的 ID 集合；起点不存在或已删除时返回空集合。 */
    Set<Long> getChildDeptIds(long id);

    /** 查询部门负责人 ID；部门不存在、已删除或未设置负责人时返回空。 */
    Optional<Long> getDeptLeaderId(long deptId);

    /**
     * 校验入参中的所有部门是否存在且未删除（禁用部门可通过校验）；入参为 null 或空集合时直接放行。
     * @throws com.codecodify.crm.core.common.error.BusinessException 任一部门不存在或已删除
     */
    void validateDeptsExist(Collection<Long> ids);
}
