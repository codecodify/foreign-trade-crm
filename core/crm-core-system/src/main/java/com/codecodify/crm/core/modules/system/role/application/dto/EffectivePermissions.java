package com.codecodify.crm.core.modules.system.role.application.dto;

import java.util.Set;

/**
 * 用户本次认证的有效角色编码与权限集合（不可变）。
 * 每次从最新数据库记录加载：仅当角色启用、授权有效、菜单启用且全部上级均启用时，权限才生效。
 */
public record EffectivePermissions(Set<String> roleCodes, Set<String> permissions) {

    public EffectivePermissions {
        roleCodes = Set.copyOf(roleCodes);
        permissions = Set.copyOf(permissions);
    }
}
