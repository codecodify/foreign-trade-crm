package com.codecodify.crm.core.modules.system.api.user;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 跨模块的用户资料与账号状态契约，ID 保持 Java long/Long，不携带 HTTP 或持久化类型。
 * 批量资料查询包含禁用用户、排除已删除记录，供历史单据显示名字；用于新引用的校验
 * 必须走 {@link #validateUsersExist(Collection)}。在线判断见 {@link OnlineStatusApi}。
 */
public interface UserApi {

    /** 查询用户快照；用户不存在或已删除时返回空。 */
    Optional<UserDto> getUser(long id);

    /**
     * 批量查询不可变快照；null/空集合返回不可变空列表，缺失、已删除记录被跳过，
     * 禁用用户仍返回。不承诺结果与入参顺序或重复次数对应。
     */
    List<UserDto> getUsers(Collection<Long> ids);

    /**
     * 查询挂靠任一给定部门的用户快照（含禁用）；null/空集合返回不可变空列表。
     * 部门为空的用户不属于任何部门，不会出现在任何部门的结果里。
     */
    List<UserDto> getUsersByDeptIds(Collection<Long> deptIds);

    /**
     * 校验所有不同 ID 对应的用户存在且启用；null/空集合无校验目标。
     * @throws com.codecodify.crm.core.common.error.BusinessException 任一用户缺失、已删除或已禁用
     */
    void validateUsersExist(Collection<Long> ids);

    /**
     * 同一事务内禁用账号并吊销全部登录会话；用于离职冻结等跨域交接入口。
     * @throws com.codecodify.crm.core.common.error.BusinessException 用户不存在或已删除
     */
    void disableUser(long id);
}
