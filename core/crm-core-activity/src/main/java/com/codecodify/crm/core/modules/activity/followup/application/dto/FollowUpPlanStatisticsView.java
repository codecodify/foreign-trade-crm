package com.codecodify.crm.core.modules.activity.followup.application.dto;

/**
 * 跟进完成率只读视图（跟进计划以每条跟进记录登记的下次联系时间计）。
 *
 * @param dueCount  指定时间区间内到期的跟进计划数
 * @param doneCount 其中已完成的计划数：登记计划之后、截止区间结束时刻，同一业务对象又产生了跟进记录
 */
public record FollowUpPlanStatisticsView(long dueCount, long doneCount) {
}
