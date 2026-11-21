package com.codecodify.crm.core.modules.system.auth.application.port;

import com.codecodify.crm.core.modules.system.auth.application.dto.LoginLogPageQuery;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginLogPageView;

import java.time.Instant;

/**
 * 登录日志读写接口（只新增与分页查询，不更新也不删除）。message 仅允许写入固定的失败原因码，
 * 严禁写入密码或明文 Token。
 */
public interface LoginLogStore {

    /** 记录一次登录尝试（成功或失败）；账号可为不存在账号。 */
    void record(String username, boolean success, String ip, String userAgent, String message, Instant now);

    /** 按条件分页查询登录审计日志，按时间及主键倒序排列。 */
    LoginLogPageView queryPage(LoginLogPageQuery query);
}
