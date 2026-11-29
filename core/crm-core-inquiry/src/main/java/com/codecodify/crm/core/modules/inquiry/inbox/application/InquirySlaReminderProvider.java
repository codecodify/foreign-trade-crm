package com.codecodify.crm.core.modules.inquiry.inbox.application;

import com.codecodify.crm.core.modules.activity.api.ReminderProvider;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderItemDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderPageDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderType;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryPageView;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryView;
import com.codecodify.crm.core.modules.inquiry.inbox.application.port.InquiryQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * 询盘首次回复 24 小时 SLA 预警与超时提醒提供者（包内可见）：
 * 实现 {@link ReminderProvider}（{@link ReminderType#INQUIRY_SLA_WARNING}），
 * 将当前登录用户本人名下处于“已分配（待首次回复）”且距 SLA 截止不足 4 小时或已超时的询盘推送到统一提醒中心。
 */
@Component
@RequiredArgsConstructor
class InquirySlaReminderProvider implements ReminderProvider {

    static final Duration SLA_WARNING_WINDOW = Duration.ofHours(4);

    private final InquiryQueryPort inquiryQueries;
    private final Clock clock;

    @Override
    public ReminderType reminderType() {
        return ReminderType.INQUIRY_SLA_WARNING;
    }

    @Override
    public long countReminders(long currentUserId) {
        if (currentUserId <= 0L) {
            return 0L;
        }
        Instant threshold = clock.instant().plus(SLA_WARNING_WINDOW);
        return inquiryQueries.countSlaWarningInquiries(currentUserId, threshold);
    }

    @Override
    public ReminderPageDto queryReminders(long currentUserId, int pageNo, int pageSize) {
        if (currentUserId <= 0L) {
            return new ReminderPageDto(0L, List.of());
        }
        Instant now = clock.instant();
        Instant threshold = now.plus(SLA_WARNING_WINDOW);
        InquiryPageView page = inquiryQueries.getSlaWarningInquiryPage(
                currentUserId, threshold, pageNo, pageSize);
        List<ReminderItemDto> items = page.items().stream()
                .map(v -> toReminderItem(v, now))
                .toList();
        return new ReminderPageDto(page.total(), items);
    }

    private static ReminderItemDto toReminderItem(InquiryView view, Instant now) {
        boolean overdue = view.slaDeadlineTime() != null && !view.slaDeadlineTime().isAfter(now);
        String prefix = overdue ? "【首响已超时】" : "【首响即将到期】";
        String subtitle = "等级 " + view.grade()
                + (view.companyName() != null ? " · " + view.companyName() : "")
                + (view.email() != null ? " (" + view.email() + ")" : "");
        return new ReminderItemDto(
                ReminderType.INQUIRY_SLA_WARNING,
                InquiryAccessAuthorizer.BIZ_TYPE_INQUIRY,
                view.id(),
                view.customerId(),
                prefix + view.subject(),
                subtitle,
                view.slaDeadlineTime());
    }
}
