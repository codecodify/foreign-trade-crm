package com.codecodify.crm.core.modules.system.api.auth;

import java.util.Optional;
import java.util.Set;

/**
 * 本次请求的登录身份快照，由认证过滤器在每次有效 Token 校验时构造。
 * 权限与角色集合为不可变快照，同次请求复用，不在请求中途改库；
 * {@code deptId} 可空，缺失部门不表示根部门或全公司。
 * 纯 Java 契约，不暴露 Spring Security、Servlet 或 ORM 类型。
 */
public record LoginUser(long id, Long deptId, Set<String> permissions,
                        Set<String> roleCodes, boolean passwordChangeRequired) {

    public LoginUser {
        permissions = Set.copyOf(permissions);
        roleCodes = Set.copyOf(roleCodes);
    }
}
