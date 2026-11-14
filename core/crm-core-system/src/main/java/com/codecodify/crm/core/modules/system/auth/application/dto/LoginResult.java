package com.codecodify.crm.core.modules.system.auth.application.dto;

import com.codecodify.crm.core.modules.system.api.auth.LoginUser;

import java.time.Instant;

/**
 * 登录成功结果：明文 Token 只随本次结果返回一次，不落库、不记日志；
 * userInfo 为当前登录用户信息（含权限集合与强制改密标志）。
 */
public record LoginResult(String token, Instant expireTime, LoginUser userInfo) {

    /** 读取是否需要强制改密，供响应顶层字段使用。 */
    public boolean passwordChangeRequired() {
        return userInfo.passwordChangeRequired();
    }
}
