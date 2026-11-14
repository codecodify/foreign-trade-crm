package com.codecodify.crm.core.modules.system.api.user;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 跨模块用户信息与账号状态查询接口。
 * 批量资料查询会跳过已删除记录、保留禁用用户，便于历史单据正常展示姓名；
 * 若要校验新业务引用是否有效，请调用 {@link #validateUsersExist(Collection)}。在线状态判断见 {@link OnlineStatusApi}。
 */
public interface UserApi {

    /** 查询用户信息；用户不存在或已删除时返回空。 */
    Optional<UserDto> getUser(long id);

    /**
     * 批量查询用户信息；入参为 null 或空集合时返回空列表，不存在或已删除的记录会被跳过（禁用用户仍返回）。
     * 返回顺序不保证与入参一致。
     */
    List<UserDto> getUsers(Collection<Long> ids);

    /**
     * 查询指定部门列表下的所有用户（含禁用用户）；入参为 null 或空集合时返回空列表。
     * 未分配部门的用户不会出现在任何部门的查询结果中。
     */
    List<UserDto> getUsersByDeptIds(Collection<Long> deptIds);

    /**
     * 校验入参中的所有用户均存在且处于启用状态；入参为 null 或空集合时直接放行。
     * @throws com.codecodify.crm.core.common.error.BusinessException 任一用户不存在、已删除或已禁用
     */
    void validateUsersExist(Collection<Long> ids);

    /**
     * 同一事务内禁用账号并使其全部登录会话失效，适用于员工离职冻结等场景。
     * @throws com.codecodify.crm.core.common.error.BusinessException 用户不存在或已删除
     */
    void disableUser(long id);
}
