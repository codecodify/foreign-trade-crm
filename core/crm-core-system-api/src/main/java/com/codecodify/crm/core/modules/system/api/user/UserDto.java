package com.codecodify.crm.core.modules.system.api.user;

/**
 * 对外暴露的用户基础信息（不含密码哈希和内部审计字段）。
 * 进程内传递保留 email/mobile 原值，接口输出脱敏由脱敏模块统一处理。
 *
 * @param id       用户 ID
 * @param username 登录账号，创建后不可修改
 * @param nickname 显示名（真实姓名）
 * @param deptId   所属部门 ID，null 表示未分配部门，不代表根部门或全公司范围
 * @param email    工作邮箱，可为空
 * @param mobile   手机号，可为空
 * @param status   0 启用、1 禁用；禁用用户仍可查出，用于历史单据展示
 */
public record UserDto(
        long id, String username, String nickname, Long deptId,
        String email, String mobile, int status) {
}
