package com.codecodify.crm.core.modules.system.auth.application.dto;

/** 登录命令：账号、密码及来源客户端信息（IP、User-Agent）供审计与日志。 */
public record LoginCommand(String username, String password, String ip, String userAgent) {
    public LoginCommand {
        ip = bounded(ip, 64);
        userAgent = bounded(userAgent, 512);
    }

    /** 按数据库字符宽度裁剪审计元数据，保留完整 Unicode 码点。 */
    private static String bounded(String value, int limit) {
        if (value == null || value.codePointCount(0, value.length()) <= limit) {
            return value;
        }
        return value.substring(0, value.offsetByCodePoints(0, limit));
    }
}
