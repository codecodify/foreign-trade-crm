package com.codecodify.crm.core.modules.system.user.application.dto;

/**
 * 认证登录用的用户凭据投影：仅在 System 内部传递给认证子域，不对外暴露，也不用于普通查询。
 * 携带密码哈希仅供 BCrypt 校验，绝不写入日志或响应。
 *
 * @param id                       用户 ID
 * @param passwordHash             BCrypt 密码哈希
 * @param status                   0 启用、1 禁用
 * @param deptId                   所属部门 ID，null 表示未分配
 * @param passwordChangeRequired   是否强制改密
 */
public record UserCredential(long id, String passwordHash, int status, Long deptId,
                             boolean passwordChangeRequired) {
}
