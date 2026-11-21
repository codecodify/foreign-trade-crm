package com.codecodify.crm.core.modules.system.role.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Set;

/** 角色数据范围分配命令。 */
public record AssignDataScopeCommand(long roleId, int dataScope, Set<Long> deptIds) {

    public AssignDataScopeCommand {
        if (roleId <= 0) {
            throw new InvalidParameterException("roleId 必须为正");
        }
        if (dataScope < 1 || dataScope > 5) {
            throw new InvalidParameterException("dataScope 只接受 1 至 5 之间的整数");
        }
        deptIds = deptIds == null ? Set.of() : Set.copyOf(deptIds);
        if (dataScope == 2 && deptIds.isEmpty()) {
            throw new InvalidParameterException("自定义数据范围 (dataScope = 2) 必须至少指定一个部门");
        }
    }
}
