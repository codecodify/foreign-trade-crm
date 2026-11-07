package com.codecodify.crm.core.modules.system.role.application.dto;

/** 用户启用且有效授权的角色授予事实（角色 ID 与编码）。 */
public record RoleGrant(long id, String code) {
}
