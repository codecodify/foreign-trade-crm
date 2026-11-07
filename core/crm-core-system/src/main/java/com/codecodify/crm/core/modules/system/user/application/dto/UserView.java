package com.codecodify.crm.core.modules.system.user.application.dto;

import java.time.Instant;
import java.time.LocalTime;

/**
 * 应用内部的不可变用户查询视图，不暴露 ORM 或领域可变对象，也不携带密码哈希。
 *
 * @param id                       用户 ID
 * @param username                 登录账号
 * @param nickname                 显示名
 * @param deptId                   所属部门 ID，null 表示未分配
 * @param email                    工作邮箱，可为空
 * @param mobile                   手机号，可为空
 * @param workStartTime            个人上班时间，null 表示跟随全局
 * @param workEndTime              个人下班时间，null 表示跟随全局
 * @param passwordChangeRequired   是否强制改密
 * @param status                   0 启用、1 禁用
 * @param remark                   备注，可为空
 * @param createTime               创建时间（UTC）
 */
public record UserView(
        long id, String username, String nickname, Long deptId,
        String email, String mobile, LocalTime workStartTime, LocalTime workEndTime,
        boolean passwordChangeRequired, int status, String remark, Instant createTime) {
}
