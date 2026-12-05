package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.FollowUpCompletionView;

import java.math.BigDecimal;

/**
 * 跟进完成率卡片。跟进计划以每条跟进记录登记的下次联系时间计。
 *
 * @param dueCount       期内到期的跟进计划数
 * @param doneCount      其中已完成的计划数：登记计划之后、截止 endTime，同一业务对象又产生了跟进记录
 * @param completionRate 跟进完成率（百分数）；到期计划数为 0 时为空
 */
public record FollowUpCompletionResponse(long dueCount, long doneCount, BigDecimal completionRate) {

    public static FollowUpCompletionResponse from(FollowUpCompletionView view) {
        return new FollowUpCompletionResponse(view.dueCount(), view.doneCount(), view.completionRate());
    }
}
