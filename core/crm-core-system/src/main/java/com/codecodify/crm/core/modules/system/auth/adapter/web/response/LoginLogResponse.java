package com.codecodify.crm.core.modules.system.auth.adapter.web.response;

import com.codecodify.crm.core.modules.system.auth.application.dto.LoginLogView;

import java.time.Instant;

/** 登录审计日志单条响应，ID 使用十进制字符串。 */
public record LoginLogResponse(
        String id,
        String username,
        boolean success,
        String ip,
        String userAgent,
        String message,
        Instant createTime) {

    public static LoginLogResponse from(LoginLogView view) {
        return new LoginLogResponse(
                Long.toString(view.id()),
                view.username(),
                view.success(),
                view.ip(),
                view.userAgent(),
                view.message(),
                view.createTime());
    }
}
