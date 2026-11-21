package com.codecodify.crm.core.modules.system.auth.adapter.web.response;

import java.util.List;

/** 登录日志分页响应。 */
public record LoginLogPageResponse(long total, List<LoginLogResponse> list) {

    public LoginLogPageResponse {
        list = list == null ? List.of() : List.copyOf(list);
    }
}
