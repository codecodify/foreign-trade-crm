package com.codecodify.crm.core.modules.system.user.adapter.web.response;

import com.codecodify.crm.core.modules.system.user.adapter.web.binding.UserHttpIds;
import com.codecodify.crm.core.modules.system.user.application.dto.UserView;

import java.time.Instant;
import java.time.LocalTime;

/**
 * 用户详情/列表响应，ID 使用十进制字符串。email/mobile 当前输出业务原值；
 * 敏感字段模块（06）落地后由输出层按 ALWAYS_MASKED/BY_PERMISSION 脱敏，不在本类型内处理。
 */
public record UserResponse(
        String id, String username, String nickname, String deptId,
        String email, String mobile, LocalTime workStartTime, LocalTime workEndTime,
        boolean passwordChangeRequired, int status, String remark, Instant createTime) {

    /** 应用视图转响应。 */
    public static UserResponse from(UserView user) {
        return new UserResponse(
                Long.toString(user.id()), user.username(), user.nickname(),
                UserHttpIds.format(user.deptId()), user.email(), user.mobile(),
                user.workStartTime(), user.workEndTime(),
                user.passwordChangeRequired(), user.status(), user.remark(), user.createTime());
    }
}
