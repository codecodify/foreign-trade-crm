package com.codecodify.crm.core.modules.system.auth.adapter.web.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 账号密码登录请求；账号与密码均由 Jakarta Validation 约束非空。 */
public record AuthLoginRequest(
        @NotBlank @Size(max = 64) String username,
        @NotBlank String password) {
}
