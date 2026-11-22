package com.codecodify.crm.core.modules.activity.reminder.adapter.web.request;

import com.codecodify.crm.core.common.pagination.PageSize;

/**
 * 提醒中心分页查询请求参数。
 */
public record ReminderPageRequest(
        String type,
        Integer pageNo,
        Integer pageSize) {

    public int resolvedPageNo() {
        return pageNo == null ? 1 : pageNo;
    }

    public int resolvedPageSize() {
        return pageSize == null ? 20 : PageSize.normalize(pageSize);
    }
}
