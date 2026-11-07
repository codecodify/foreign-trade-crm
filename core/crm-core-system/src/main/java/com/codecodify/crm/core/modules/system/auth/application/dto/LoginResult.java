package com.codecodify.crm.core.modules.system.auth.application.dto;

import com.codecodify.crm.core.modules.system.api.auth.LoginUser;

import java.time.Instant;

/**
 * 登录成功结果：明文 Token 只随本结果返回一次，不落库、不记日志；
 * userInfo 为本次请求的身份快照（含权限集合与待改密标志）。
 */
public record LoginResult(String token, Instant expireTime, LoginUser userInfo) {

    /** 待改密标志取自身份快照，供响应顶层字段使用。 */
    public boolean passwordChangeRequired() {
        return userInfo.passwordChangeRequired();
    }
}
