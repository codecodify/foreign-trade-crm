package com.codecodify.crm.core.modules.system.auth.application.dto;

import java.time.Instant;

/** 已入库的有效会话信息，供认证校验与滑动续期使用。 */
public record StoredToken(long id, long userId, Instant expireTime, Instant lastAccessTime) {
}
