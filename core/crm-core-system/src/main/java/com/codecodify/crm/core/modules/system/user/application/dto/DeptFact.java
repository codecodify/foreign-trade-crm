package com.codecodify.crm.core.modules.system.user.application.dto;

/**
 * 部门事实的最小只读载体：仅承载用户挂靠部门时的存在与启用状态，
 * 不代表组织详情或授权。锁定读由端口保证，见 UserDeptPort。
 *
 * @param id     部门 ID
 * @param status 0 启用、1 禁用
 */
public record DeptFact(long id, int status) {
}
