package com.codecodify.crm.core.modules.system.user.adapter.web.response;

import com.codecodify.crm.core.modules.system.user.application.dto.CreatedUser;

/** 创建用户响应；password 为本次使用的明文初始密码，仅此一次返回。 */
public record UserCreateResponse(String id, String password) {

    /** 创建结果转响应。 */
    public static UserCreateResponse from(CreatedUser created) {
        return new UserCreateResponse(Long.toString(created.id()), created.initialPassword());
    }
}
