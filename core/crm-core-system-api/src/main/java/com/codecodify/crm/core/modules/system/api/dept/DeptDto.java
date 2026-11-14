package com.codecodify.crm.core.modules.system.api.dept;

/**
 * 对外暴露的部门基础信息。
 *
 * @param id           部门 ID
 * @param parentId     父部门 ID，顶级部门为 0
 * @param name         部门名称
 * @param leaderUserId 负责人用户 ID，null 表示未设置，不代表该用户当前一定有效
 * @param status       0 启用、1 禁用
 */
public record DeptDto(
        long id, long parentId, String name, Long leaderUserId, int status) {
}
