package com.codecodify.crm.core.modules.system.role.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/** 角色菜单分配命令：以 menuIds 为保存后的完整集合，expectedMenuIds 为读取时的旧集合。 */
public record AssignMenuCommand(long roleId, Set<Long> expectedMenuIds, Set<Long> menuIds) {

    public AssignMenuCommand {
        if (roleId <= 0) {
            throw new InvalidParameterException("roleId 必须为正");
        }
        expectedMenuIds = normalizeIds("expectedMenuIds", expectedMenuIds);
        menuIds = normalizeIds("menuIds", menuIds);
    }

    static Set<Long> normalizeIds(String field, Collection<Long> ids) {
        if (ids == null) {
            throw new InvalidParameterException(field + " 不能为空（空集合请传 []）");
        }
        Set<Long> distinct = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id == null || id <= 0) {
                throw new InvalidParameterException(field + " 必须为正 ID");
            }
            if (!distinct.add(id)) {
                throw new InvalidParameterException(field + " 不允许重复项");
            }
        }
        if (distinct.size() > 256) {
            throw new InvalidParameterException(field + " 最多 256 个");
        }
        return Set.copyOf(distinct);
    }
}
