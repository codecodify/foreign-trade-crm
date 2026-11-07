package com.codecodify.crm.core.modules.system.auth.application.port;

import java.time.Instant;

/**
 * 登录日志存储契约；只增，不更新、不逻辑删除。message 仅受控原因码，
 * 实现与调用方都不得写入密码或明文 Token。
 */
public interface LoginLogStore {

    /** 记录一次登录尝试（成功或失败）；账号可为不存在账号。 */
    void record(String username, boolean success, String ip, String userAgent, String message, Instant now);
}
