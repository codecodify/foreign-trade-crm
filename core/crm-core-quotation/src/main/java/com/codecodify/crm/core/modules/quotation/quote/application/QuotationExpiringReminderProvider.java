package com.codecodify.crm.core.modules.quotation.quote.application;

import com.codecodify.crm.core.modules.activity.api.ReminderProvider;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderItemDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderPageDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderType;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationPageView;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationView;
import com.codecodify.crm.core.modules.quotation.quote.application.port.QuotationQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

/**
 * 报价单有效期即将届满提醒提供者（包内可见）：
 * 实现 {@link ReminderProvider}（{@link ReminderType#QUOTATION_EXPIRING}），
 * 将当前登录用户本人名下处于“已批准”或“已发送”且距有效期截止不足 7 天或已过期的报价单推送至统一提醒中心。
 */
@Component
@RequiredArgsConstructor
class QuotationExpiringReminderProvider implements ReminderProvider {

    static final int EXPIRING_WARNING_DAYS = 7;

    private final QuotationQueryPort quotationQueries;
    private final Clock clock;

    @Override
    public ReminderType reminderType() {
        return ReminderType.QUOTATION_EXPIRING;
    }

    @Override
    public long countReminders(long currentUserId) {
        if (currentUserId <= 0L) {
            return 0L;
        }
        LocalDate thresholdDate = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC)
                .plusDays(EXPIRING_WARNING_DAYS);
        return quotationQueries.countExpiringQuotations(currentUserId, thresholdDate);
    }

    @Override
    public ReminderPageDto queryReminders(long currentUserId, int pageNo, int pageSize) {
        if (currentUserId <= 0L) {
            return new ReminderPageDto(0L, List.of());
        }
        LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
        LocalDate thresholdDate = today.plusDays(EXPIRING_WARNING_DAYS);
        QuotationPageView page = quotationQueries.getExpiringQuotationPage(
                currentUserId, thresholdDate, pageNo, pageSize);
        List<ReminderItemDto> items = page.items().stream()
                .map(v -> toReminderItem(v, today))
                .toList();
        return new ReminderPageDto(page.total(), items);
    }

    private static ReminderItemDto toReminderItem(QuotationView view, LocalDate today) {
        boolean expired = view.validUntil() != null && view.validUntil().isBefore(today);
        String prefix = expired ? "【报价已过期】" : "【报价即将到期】";
        String subtitle = view.incoterm() + " " + view.currency() + " " + view.totalAmount()
                + " · 有效期至 " + view.validUntil();
        Instant referenceTime = view.validUntil() == null
                ? view.createTime()
                : view.validUntil().atStartOfDay(ZoneOffset.UTC).toInstant();
        return new ReminderItemDto(
                ReminderType.QUOTATION_EXPIRING,
                QuotationAccessAuthorizer.BIZ_TYPE_QUOTATION,
                view.id(),
                view.customerId(),
                prefix + view.quoteNo(),
                subtitle,
                referenceTime);
    }
}
