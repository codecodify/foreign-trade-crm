package com.codecodify.crm.core.modules.system.user.application.dto;

/**
 * 登录认证使用的用户凭据信息（含密码哈希），仅在 system 模块内部传递给认证逻辑使用，
 * 绝不写入日志或对外返回。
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
