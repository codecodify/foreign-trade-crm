package com.codecodify.crm.core.modules.system.security;

/** 安全链统一的 JSON 错误体，与统一错误映射保持相同的 {code, message} 结构；仅安全适配内部使用。 */
record SecurityErrorBody(int code, String message) {
}
