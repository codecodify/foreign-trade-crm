package com.codecodify.crm.core.modules.system.user.application.dto;

import java.util.List;

/** 用户分页结果；total 为过滤后的总数，items 为当前页的不可变快照。 */
public record UserPageView(long total, List<UserView> items) {

    /** 保证对外快照不可变。 */
    public UserPageView {
        items = List.copyOf(items);
    }
}
