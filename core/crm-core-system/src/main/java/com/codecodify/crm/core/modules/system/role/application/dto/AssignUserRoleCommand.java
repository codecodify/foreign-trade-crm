package com.codecodify.crm.core.modules.system.role.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Set;

/** 用户角色分配命令：以 roleIds 为保存后的完整集合，expectedRoleIds 为读取时的旧集合。 */
public record AssignUserRoleCommand(long userId, Set<Long> expectedRoleIds, Set<Long> roleIds) {

    public AssignUserRoleCommand {
        if (userId <= 0) {
            throw new InvalidParameterException("userId 必须为正");
        }
        expectedRoleIds = AssignMenuCommand.normalizeIds("expectedRoleIds", expectedRoleIds);
        roleIds = AssignMenuCommand.normalizeIds("roleIds", roleIds);
    }
}
