package com.codecodify.crm.core.modules.system.api.role;

import com.codecodify.crm.core.common.error.BusinessException;

import java.util.Collection;
import java.util.Set;

/**
 * 跨模块的角色事实契约，ID 使用 Java long/Long，不携带 HTTP 或持久化类型。
 * 只返回启用且有效授权的角色编码；角色禁用、删除或授权关系失效后不再出现。
 * 纯 Java 契约，不暴露 Spring Security、Servlet 或 ORM 类型。
 */
public interface RoleApi {

    /** 返回用户当前启用且有效授权的角色编码不可变快照；无有效角色返回空集合。 */
    Set<String> getRoleCodesByUserId(long userId);

    /**
     * 校验所有不同 ID 对应的角色存在、启用且未删除；null/空集合无校验目标。
     * @throws BusinessException 任一角色缺失、已删除或已禁用
     */
    void validateRolesExist(Collection<Long> ids);
}
