package com.codecodify.crm.core.modules.activity.followup.application.dto;

import java.util.List;

/**
 * 跟进记录分页只读视图。
 */
public record FollowUpPageView(long total, List<FollowUpView> items) {

    public FollowUpPageView {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
