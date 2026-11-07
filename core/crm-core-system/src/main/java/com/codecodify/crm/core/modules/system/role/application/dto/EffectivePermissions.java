package com.codecodify.crm.core.modules.system.role.application.dto;

import java.util.Set;

/**
 * 用户本次认证的有效角色编码与权限串集合，均为不可变快照。
 * 由最新持久化数据加载：仅启用角色、有效授权、启用菜单且祖先链有效时权限才生效。
 */
public record EffectivePermissions(Set<String> roleCodes, Set<String> permissions) {

    public EffectivePermissions {
        roleCodes = Set.copyOf(roleCodes);
        permissions = Set.copyOf(permissions);
    }
}
