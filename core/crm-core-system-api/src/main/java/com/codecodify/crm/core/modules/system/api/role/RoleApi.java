package com.codecodify.crm.core.modules.system.api.role;

import com.codecodify.crm.core.common.error.BusinessException;

import java.util.Collection;
import java.util.Set;

/**
 * 跨模块角色查询接口，仅返回当前启用且未取消授权的角色编码；角色禁用、删除或解除授权后不再返回。
 */
public interface RoleApi {

    /** 查询用户当前生效的角色编码集合（不可变）；无有效角色时返回空集合。 */
    Set<String> getRoleCodesByUserId(long userId);

    /**
     * 校验所有不同 ID 对应的角色存在、启用且未删除；null/空集合无校验目标。
     * @throws BusinessException 任一角色缺失、已删除或已禁用
     */
    void validateRolesExist(Collection<Long> ids);
}
