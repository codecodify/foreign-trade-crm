package com.codecodify.crm.core.modules.system.role.application.dto;

/** 用户已启用且有效授权的角色信息（角色 ID 与编码）。 */
public record RoleGrant(long id, String code) {
}
