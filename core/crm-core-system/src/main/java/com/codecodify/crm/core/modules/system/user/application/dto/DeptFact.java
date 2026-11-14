package com.codecodify.crm.core.modules.system.user.application.dto;

/**
 * 用户挂靠部门校验所需的精简部门信息（通过加行锁查询获得，仅含部门 ID 与状态）。
 *
 * @param id     部门 ID
 * @param status 0 启用、1 禁用
 */
public record DeptFact(long id, int status) {
}
