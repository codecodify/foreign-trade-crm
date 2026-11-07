package com.codecodify.crm.core.modules.system.auth.application.dto;

import java.time.Instant;

/** 新建登录会话的输入载体；token 由服务层安全随机生成，adapter 只负责持久化。 */
public record TokenEntry(long userId, String token, Instant expireTime, Instant lastAccessTime,
                         String ip, String userAgent) {
}
