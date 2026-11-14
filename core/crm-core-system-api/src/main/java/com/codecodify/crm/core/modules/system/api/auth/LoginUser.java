package com.codecodify.crm.core.modules.system.api.auth;

import java.util.Optional;
import java.util.Set;

/**
 * 当前请求周期内的登录用户信息，由认证过滤器在 Token 校验通过后构建。
 * 权限与角色集合在同一次请求内不可变；{@code deptId} 可能为 null，不表示根部门或全公司。
 */
public record LoginUser(long id, Long deptId, Set<String> permissions,
                        Set<String> roleCodes, boolean passwordChangeRequired) {

    public LoginUser {
        permissions = Set.copyOf(permissions);
        roleCodes = Set.copyOf(roleCodes);
    }
}
