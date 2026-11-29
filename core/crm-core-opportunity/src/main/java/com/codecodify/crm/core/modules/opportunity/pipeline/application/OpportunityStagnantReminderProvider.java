package com.codecodify.crm.core.modules.opportunity.pipeline.application;

import com.codecodify.crm.core.modules.activity.api.ReminderProvider;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderItemDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderPageDto;
import com.codecodify.crm.core.modules.activity.api.dto.ReminderType;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityPageView;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityView;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.port.OpportunityQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * 商机阶段停滞提醒提供者（包内可见，对齐业务规则手册 §2.4 Pipedrive Rotting）：
 * 实现 {@link ReminderProvider}（{@link ReminderType#OPPORTUNITY_STAGNANT}），
 * 将当前登录用户本人名下超过 14 天未产生有效活动的进行中商机推送至统一提醒中心。
 */
@Component
@RequiredArgsConstructor
class OpportunityStagnantReminderProvider implements ReminderProvider {

    static final Duration STAGNANT_THRESHOLD = Duration.ofDays(14);

    private final OpportunityQueryPort opportunityQueries;
    private final Clock clock;

    @Override
    public ReminderType reminderType() {
        return ReminderType.OPPORTUNITY_STAGNANT;
    }

    @Override
    public long countReminders(long currentUserId) {
        if (currentUserId <= 0L) {
            return 0L;
        }
        Instant threshold = clock.instant().minus(STAGNANT_THRESHOLD);
        return opportunityQueries.countStagnantOpportunities(currentUserId, threshold);
    }

    @Override
    public ReminderPageDto queryReminders(long currentUserId, int pageNo, int pageSize) {
        if (currentUserId <= 0L) {
            return new ReminderPageDto(0L, List.of());
        }
        Instant threshold = clock.instant().minus(STAGNANT_THRESHOLD);
        OpportunityPageView page = opportunityQueries.getStagnantOpportunityPage(
                currentUserId, threshold, pageNo, pageSize);
        List<ReminderItemDto> items = page.items().stream()
                .map(OpportunityStagnantReminderProvider::toReminderItem)
                .toList();
        return new ReminderPageDto(page.total(), items);
    }

    private static ReminderItemDto toReminderItem(OpportunityView view) {
        String subtitle = "阶段：" + view.stage()
                + " · 赢率 " + view.winRate() + "%"
                + " · 预计金额 " + view.currency() + " " + view.expectedAmount();
        return new ReminderItemDto(
                ReminderType.OPPORTUNITY_STAGNANT,
                OpportunityAccessAuthorizer.BIZ_TYPE_OPPORTUNITY,
                view.id(),
                view.customerId(),
                "【商机停滞】" + view.name(),
                subtitle,
                view.lastActivityTime());
    }
}
