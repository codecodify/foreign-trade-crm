package com.codecodify.crm.core.modules.system.auth.application.dto;

import java.time.Instant;

/** 登录审计日志单条视图。 */
public record LoginLogView(
        long id,
        String username,
        boolean success,
        String ip,
        String userAgent,
        String message,
        Instant createTime) {
}
