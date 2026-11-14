package com.codecodify.crm.core.modules.system.support.password;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.nio.charset.StandardCharsets;

/** 登录、创建与改密共享的 BCrypt 明文输入约束。 */
public final class BcryptPasswordInput {
    private static final int MAX_BYTES = 72;

    private BcryptPasswordInput() {
    }

    public static void require(String password, String field) {
        if (password == null || password.isBlank()) {
            throw new InvalidParameterException(field + " 不能为空");
        }
        if (password.length() > MAX_BYTES || password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new InvalidParameterException(field + " 最长 " + MAX_BYTES + " 字节");
        }
    }
}
