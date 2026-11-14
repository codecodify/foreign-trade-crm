package com.codecodify.crm.core.modules.system.user.adapter.web.response;

import java.util.List;

/** 用户分页响应。 */
public record UserPageResponse(long total, List<UserResponse> list) {

    /** 防御性拷贝，确保列表不可变。 */
    public UserPageResponse {
        list = List.copyOf(list);
    }
}
