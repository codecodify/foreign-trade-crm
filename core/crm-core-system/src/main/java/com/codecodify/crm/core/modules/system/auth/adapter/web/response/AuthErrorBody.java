package com.codecodify.crm.core.modules.system.auth.adapter.web.response;

/** 登录失败的统一错误体，与安全链及统一错误映射保持相同的 {code, message} 结构。 */
public record AuthErrorBody(int code, String message) {
}
