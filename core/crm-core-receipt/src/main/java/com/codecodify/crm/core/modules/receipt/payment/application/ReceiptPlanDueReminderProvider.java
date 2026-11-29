package com.codecodify.crm.core.modules.receipt.payment.application;

import com.codecodify.crm.core.modules.activity.api.ReminderProvider;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderItemDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderPageDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderType;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanPageView;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanView;
import com.codecodify.crm.core.modules.receipt.payment.application.port.ReceiptQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

/**
 * 回款计划到期提醒提供者（包内可见，对齐业务规则手册 §3.12）：
 * 实现 {@link ReminderProvider}（{@link ReminderType#RECEIPT_PLAN_DUE}），
 * 将当前登录用户本人名下处于“待回款（{@code status = 0}）”且距计划回款日期不足 3 天或已逾期的回款计划推送至统一提醒中心。
 */
@Component
@RequiredArgsConstructor
class ReceiptPlanDueReminderProvider implements ReminderProvider {

    static final int DUE_WARNING_DAYS = 3;

    private final ReceiptQueryPort receiptQueries;
    private final Clock clock;

    @Override
    public ReminderType reminderType() {
        return ReminderType.RECEIPT_PLAN_DUE;
    }

    @Override
    public long countReminders(long currentUserId) {
        if (currentUserId <= 0L) {
            return 0L;
        }
        LocalDate thresholdDate = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC)
                .plusDays(DUE_WARNING_DAYS);
        return receiptQueries.countDueReceiptPlans(currentUserId, thresholdDate);
    }

    @Override
    public ReminderPageDto queryReminders(long currentUserId, int pageNo, int pageSize) {
        if (currentUserId <= 0L) {
            return new ReminderPageDto(0L, List.of());
        }
        LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
        LocalDate thresholdDate = today.plusDays(DUE_WARNING_DAYS);
        ReceiptPlanPageView page = receiptQueries.getDueReceiptPlanPage(
                currentUserId, thresholdDate, pageNo, pageSize);
        List<ReminderItemDto> items = page.items().stream()
                .map(v -> toReminderItem(v, today))
                .toList();
        return new ReminderPageDto(page.total(), items);
    }

    private static ReminderItemDto toReminderItem(ReceiptPlanView view, LocalDate today) {
        boolean overdue = view.plannedDate() != null && view.plannedDate().isBefore(today);
        String prefix = overdue ? "【回款计划已逾期】" : "【回款计划即将到期】";
        String title = prefix + "第 " + view.periodNo() + " 期 (" + view.paymentType() + ")";
        String subtitle = view.currency() + " " + view.plannedAmount()
                + " · 计划回款日 " + view.plannedDate();
        Instant referenceTime = view.plannedDate() == null
                ? view.createTime()
                : view.plannedDate().atStartOfDay(ZoneOffset.UTC).toInstant();
        return new ReminderItemDto(
                ReminderType.RECEIPT_PLAN_DUE,
                ReceiptAccessAuthorizer.BIZ_TYPE_RECEIPT_PLAN,
                view.id(),
                view.customerId(),
                title,
                subtitle,
                referenceTime);
    }
}
