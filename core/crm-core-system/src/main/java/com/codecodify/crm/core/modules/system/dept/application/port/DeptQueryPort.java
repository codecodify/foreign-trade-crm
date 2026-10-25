package com.codecodify.crm.core.modules.system.dept.application.port;

import com.codecodify.crm.core.modules.system.dept.application.dto.DeptListQuery;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptView;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** 部门只读端口；排除已删除行，保留禁用部门，集合返回不可变快照。 */
public interface DeptQueryPort {

    /** 按 ID 查询单个部门视图。 */
    Optional<DeptView> getDept(long id);

    /** 批量查询部门视图。 */
    List<DeptView> getDepts(Collection<Long> ids);

    /** 名称模糊、状态精确，按 sort/id 排序。 */
    List<DeptView> getDeptList(DeptListQuery query);

    /** 供应用层组树的完整有效集合，排序由组树助手完成。 */
    List<DeptView> getAllDepts();

    /** 包含自身及有效后代；起点不存在/已删除时为空。 */
    Set<Long> getChildDeptIds(long id);

    /** 只投影给定 ID 中存在且未删除的 ID，不以启用状态代替存在性。 */
    Set<Long> findExistingIds(Collection<Long> ids);
}
