package com.codecodify.crm.core.modules.system.user.application.port;

import com.codecodify.crm.core.modules.system.user.application.dto.DeptFact;

import java.util.Optional;

/**
 * 用户挂靠部门的引用保护端口。锁定读 sys_dept 行以与部门状态修改/删除保持
 * 一致的事务锁协议（先锁部门行，再写用户行）；启用检查由应用层基于返回事实判断。
 */
public interface UserDeptPort {

    /** 加行锁当前读未删除部门的存在与状态事实；部门缺失或已删除时返回空。 */
    Optional<DeptFact> lockDeptForUpdate(long deptId);
}
