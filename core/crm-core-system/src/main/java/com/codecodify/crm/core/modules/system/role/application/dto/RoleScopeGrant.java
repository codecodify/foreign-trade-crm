package com.codecodify.crm.core.modules.system.role.application.dto;

/** 用户已启用且有效授权的角色信息（含数据范围枚举）。 */
public record RoleScopeGrant(long id, String code, int dataScope) {
}
