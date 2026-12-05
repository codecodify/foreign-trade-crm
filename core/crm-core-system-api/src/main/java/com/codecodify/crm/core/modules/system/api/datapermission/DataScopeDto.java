package com.codecodify.crm.core.modules.system.api.datapermission;

import java.util.Set;

/**
 * 当前登录用户针对某个功能权限解析出的数据范围。
 *
 * @param permitted     是否具备该功能权限且允许按数据范围访问；为 false 时其余字段无意义
 * @param allAccess     是否为“全部数据”范围，为 true 时不需要再按人或部门过滤
 * @param deptIds       允许访问的部门 ID 集合（自定义部门、本部门、本部门及子部门的并集，可为空）
 * @param currentUserId 当前登录用户 ID
 */
public record DataScopeDto(boolean permitted, boolean allAccess, Set<Long> deptIds, long currentUserId) {

    public DataScopeDto {
        deptIds = deptIds == null ? Set.of() : Set.copyOf(deptIds);
    }
}
