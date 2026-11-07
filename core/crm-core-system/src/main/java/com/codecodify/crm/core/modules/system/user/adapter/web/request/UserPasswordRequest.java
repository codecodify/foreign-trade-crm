package com.codecodify.crm.core.modules.system.user.adapter.web.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 修改自己的密码请求；不携带用户 ID，目标身份只取自当前登录上下文，
 * 防止通过请求参数为他人改密。
 */
public record UserPasswordRequest(
        @NotBlank String oldPassword,
        @NotBlank @Size(min = 6, max = 72) String newPassword) {
}
