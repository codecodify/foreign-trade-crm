package com.codecodify.crm.core.modules.system.auth.application.port;

import java.time.Instant;

/**
 * 登录日志存储接口（只新增，不更新也不删除）。message 仅允许写入固定的失败原因码，
 * 严禁写入密码或明文 Token。
 */
public interface LoginLogStore {

    /** 记录一次登录尝试（成功或失败）；账号可为不存在账号。 */
    void record(String username, boolean success, String ip, String userAgent, String message, Instant now);
}
