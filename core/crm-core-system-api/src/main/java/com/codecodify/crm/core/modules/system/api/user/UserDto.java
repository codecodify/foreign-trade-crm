package com.codecodify.crm.core.modules.system.api.user;

/**
 * 跨模块的不可变用户资料快照，不包含密码哈希、审计字段或框架元数据。
 * email/mobile 在进程内保留业务原值，HTTP 输出层的脱敏由敏感字段模块负责。
 *
 * @param id       用户 ID
 * @param username 登录账号，创建后不可修改
 * @param nickname 显示名（真实姓名）
 * @param deptId   所属部门 ID，null 表示未分配部门，不代表根部门或全公司范围
 * @param email    工作邮箱，可为空
 * @param mobile   手机号，可为空
 * @param status   0 启用、1 禁用；禁用仍表示用户存在，历史单据可继续显示
 */
public record UserDto(
        long id, String username, String nickname, Long deptId,
        String email, String mobile, int status) {
}
