package com.codecodify.crm.core.modules.system.api.dept;

/**
 * 跨模块的不可变部门事实快照，不包含祖链、排序、审计字段或框架元数据。
 *
 * @param id           部门 ID
 * @param parentId     父部门 ID，业务根的父 ID 为虚拟根 0
 * @param name         部门名称
 * @param leaderUserId 已登记的负责人 ID，null 表示未指定，不代表有效用户校验结果
 * @param status       0 启用、1 禁用；禁用仍表示部门存在
 */
public record DeptDto(
        long id, long parentId, String name, Long leaderUserId, int status) {
}
