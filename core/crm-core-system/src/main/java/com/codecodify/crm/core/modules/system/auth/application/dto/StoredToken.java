package com.codecodify.crm.core.modules.system.auth.application.dto;

import java.time.Instant;

/** 已持久化的有效会话事实；供认证校验与滑动续期使用，不携带明文以外的敏感信息。 */
public record StoredToken(long id, long userId, Instant expireTime, Instant lastAccessTime) {
}
