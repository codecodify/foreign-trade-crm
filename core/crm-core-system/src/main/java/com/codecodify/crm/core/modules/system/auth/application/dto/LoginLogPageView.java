package com.codecodify.crm.core.modules.system.auth.application.dto;

import java.util.List;

/** 登录审计日志分页视图。 */
public record LoginLogPageView(long total, List<LoginLogView> items) {

    public LoginLogPageView {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
