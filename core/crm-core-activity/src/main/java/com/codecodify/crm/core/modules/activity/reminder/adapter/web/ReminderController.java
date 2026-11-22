package com.codecodify.crm.core.modules.activity.reminder.adapter.web;

import com.codecodify.crm.core.modules.activity.reminder.adapter.web.request.ReminderPageRequest;
import com.codecodify.crm.core.modules.activity.reminder.adapter.web.response.ReminderItemResponse;
import com.codecodify.crm.core.modules.activity.reminder.adapter.web.response.ReminderPageResponse;
import com.codecodify.crm.core.modules.activity.reminder.adapter.web.response.ReminderSummaryResponse;
import com.codecodify.crm.core.modules.activity.reminder.application.ReminderApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 工作台提醒中心 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/activity/reminder")
@RequiredArgsConstructor
public class ReminderController {

    private final ReminderApplicationService reminderService;

    @GetMapping("/summary")
    @PreAuthorize("@permission.hasPermission('activity:reminder:query')")
    public ReminderSummaryResponse getSummary() {
        return ReminderSummaryResponse.from(reminderService.getSummary());
    }

    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('activity:reminder:query')")
    public ReminderPageResponse getPage(ReminderPageRequest request) {
        ReminderPageRequest effective = request == null ? new ReminderPageRequest(null, null, null) : request;
        var page = reminderService.getReminderPage(
                effective.type(),
                effective.resolvedPageNo(),
                effective.resolvedPageSize());
        return new ReminderPageResponse(
                page.total(),
                page.items().stream().map(ReminderItemResponse::from).toList());
    }
}
