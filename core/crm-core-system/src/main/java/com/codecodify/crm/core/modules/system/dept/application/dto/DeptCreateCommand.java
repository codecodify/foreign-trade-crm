package com.codecodify.crm.core.modules.system.dept.application.dto;

/**
 * 创建部门命令。
 *
 * @param name         部门名称
 * @param parentId     父部门 ID
 * @param leaderUserId 负责人用户 ID，可为空
 * @param sort         排序值，为空时默认 0
 * @param status       状态，为空时默认 0
 */
public record DeptCreateCommand(
        String name, long parentId, Long leaderUserId, Integer sort, Integer status) {
}
