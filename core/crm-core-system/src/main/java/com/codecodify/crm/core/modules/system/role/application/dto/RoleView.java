package com.codecodify.crm.core.modules.system.role.application.dto;

/** 角色查询视图；dataScope 只读，禁用角色仍返回。 */
public record RoleView(long id, String code, String name, int dataScope, int sort, int status, String remark) {
}
