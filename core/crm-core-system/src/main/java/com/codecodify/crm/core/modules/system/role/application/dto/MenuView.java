package com.codecodify.crm.core.modules.system.role.application.dto;

/** 菜单（权限）只读视图；perms 对目录为空，禁用行保留供识别旧授权。 */
public record MenuView(long id, long parentId, String name, int type, String perms, int sort, int status) {
}
