package com.codecodify.crm.core.modules.system.user.application.dto;

/** 创建结果：initialPassword 为本次使用的明文初始密码，仅在创建响应中出现一次。 */
public record CreatedUser(long id, String initialPassword) {
}
