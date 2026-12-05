package com.codecodify.crm.core.modules.activity.api.dto;

/**
 * 供看板使用的跟进完成率统计 DTO。跟进计划以每条跟进记录登记的“下次联系时间”计，覆盖客户、线索与商机三类对象。
 *
 * @param dueCount  指定时间区间 [startTime, endTime) 内到期的跟进计划数（下次联系时间落在区间内的跟进记录数）
 * @param doneCount 其中已完成的计划数：登记计划之后、截止 endTime，同一业务对象又产生了跟进记录
 */
public record FollowUpStatisticsDto(long dueCount, long doneCount) {
}
