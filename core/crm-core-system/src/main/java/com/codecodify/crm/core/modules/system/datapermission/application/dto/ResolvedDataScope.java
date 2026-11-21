package com.codecodify.crm.core.modules.system.datapermission.application.dto;

import java.util.Set;

/**
 * 当前用户针对某个功能权限解析出的 SQL 数据范围并集。
 *
 * @param permitted     是否具备目标功能权限且允许继续执行数据范围判定
 * @param allAccess     是否包含“全部数据”范围（data_scope = 1）
 * @param deptIds       允许访问的部门 ID 集合（来自自定义部门、本部门、本部门及子部门的并集）
 * @param currentUserId 当前登录用户 ID，用于拼装本人负责人条件与协作成员子查询
 */
public record ResolvedDataScope(
        boolean permitted,
        boolean allAccess,
        Set<Long> deptIds,
        long currentUserId) {

    /** 构造不可变部门集合并确保非空。 */
    public ResolvedDataScope {
        deptIds = deptIds == null ? Set.of() : Set.copyOf(deptIds);
    }

    /** 生成无数据访问资格的拒绝结果。 */
    public static ResolvedDataScope denied(long currentUserId) {
        return new ResolvedDataScope(false, false, Set.of(), currentUserId);
    }
}
