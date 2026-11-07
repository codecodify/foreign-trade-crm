package com.codecodify.crm.core.modules.system.user.adapter.api;

import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import com.codecodify.crm.core.modules.system.user.application.UserApplicationService;
import com.codecodify.crm.core.modules.system.user.application.dto.UserView;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** 用户公开 API 适配，将内部查询结果转换为跨模块 DTO。 */
@Service
public class UserApiImpl implements UserApi {

    /** 用户应用服务。 */
    private final UserApplicationService userService;

    public UserApiImpl(UserApplicationService userService) {
        this.userService = userService;
    }

    /** 查询单个用户，不存在或已删除返回空。 */
    @Override
    public Optional<UserDto> getUser(long id) {
        return userService.getUser(id).map(UserApiImpl::toDto);
    }

    /** 批量查询用户（含禁用），仅返回存在的记录。 */
    @Override
    public List<UserDto> getUsers(Collection<Long> ids) {
        return userService.getUsers(ids).stream().map(UserApiImpl::toDto).toList();
    }

    /** 查询挂靠给定部门的用户（含禁用）。 */
    @Override
    public List<UserDto> getUsersByDeptIds(Collection<Long> deptIds) {
        return userService.getUsersByDeptIds(deptIds).stream().map(UserApiImpl::toDto).toList();
    }

    /** 校验给定用户全部存在且启用，否则抛出业务异常。 */
    @Override
    public void validateUsersExist(Collection<Long> ids) {
        userService.validateUsersExist(ids);
    }

    /** 同一事务内禁用账号并吊销全部会话。 */
    @Override
    public void disableUser(long id) {
        userService.updateUserStatus(id, 1);
    }

    /** 应用视图转跨域 DTO。 */
    private static UserDto toDto(UserView user) {
        return new UserDto(user.id(), user.username(), user.nickname(), user.deptId(),
                user.email(), user.mobile(), user.status());
    }
}
