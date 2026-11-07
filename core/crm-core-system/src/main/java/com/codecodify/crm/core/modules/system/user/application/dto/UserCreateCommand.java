package com.codecodify.crm.core.modules.system.user.application.dto;

import java.time.LocalTime;

/**
 * 创建用户命令。password 为明文初始密码；调用方未提供时由应用层安全随机生成并只返回一次。
 *
 * @param username                登录账号，创建后不可修改
 * @param password                明文初始密码，null 表示随机生成
 * @param nickname                显示名（真实姓名）
 * @param deptId                  所属部门 ID，null 表示未分配
 * @param email                   工作邮箱，可为空
 * @param mobile                  手机号，可为空
 * @param workStartTime           个人上班时间；须与下班时间同时为空或同时非空
 * @param workEndTime             个人下班时间
 * @param passwordChangeRequired 是否强制首次登录改密；普通新建用户为 false
 * @param status                  状态，null 时默认 0 启用
 * @param remark                  备注，可为空
 */
public record UserCreateCommand(
        String username, String password, String nickname, Long deptId,
        String email, String mobile, LocalTime workStartTime, LocalTime workEndTime,
        Boolean passwordChangeRequired, Integer status, String remark) {
}
