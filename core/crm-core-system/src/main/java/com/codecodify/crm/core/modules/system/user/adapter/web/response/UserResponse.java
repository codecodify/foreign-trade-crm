package com.codecodify.crm.core.modules.system.user.adapter.web.response;

import com.codecodify.crm.core.modules.system.api.sensitive.Sensitive;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveType;
import com.codecodify.crm.core.modules.system.support.web.binding.HttpIds;
import com.codecodify.crm.core.modules.system.user.application.dto.UserView;

import java.time.Instant;
import java.time.LocalTime;

/**
 * 用户详情/列表响应，ID 使用十进制字符串。
 * email 与 mobile 的脱敏由输出层按权限规则统一处理，不在此处预先裁剪。
 */
public record UserResponse(
        String id, String username, String nickname, String deptId,
        @Sensitive(type = SensitiveType.EMAIL, permission = "system:user:plain")
        String email,
        @Sensitive(type = SensitiveType.MOBILE, permission = "system:user:plain-mobile")
        String mobile,
        LocalTime workStartTime, LocalTime workEndTime,
        boolean passwordChangeRequired, int status, String remark, Instant createTime) {

    /** 应用视图转响应。 */
    public static UserResponse from(UserView user) {
        return new UserResponse(
                Long.toString(user.id()), user.username(), user.nickname(),
                HttpIds.format(user.deptId()), user.email(), user.mobile(),
                user.workStartTime(), user.workEndTime(),
                user.passwordChangeRequired(), user.status(), user.remark(), user.createTime());
    }
}
