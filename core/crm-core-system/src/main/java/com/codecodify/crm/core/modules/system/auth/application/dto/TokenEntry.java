package com.codecodify.crm.core.modules.system.auth.application.dto;

import java.time.Instant;

/** 新建登录会话的入参对象；token 由应用服务安全随机生成，持久化层只负责落库。 */
public record TokenEntry(long userId, String token, Instant expireTime, Instant lastAccessTime,
                         String ip, String userAgent) {
}
