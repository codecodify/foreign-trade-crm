package com.codecodify.crm.core.modules.activity.followup.application.port;

import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpPageQuery;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpPageView;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpPlanStatisticsView;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpView;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 跟进记录只读查询端口。
 */
public interface FollowUpQueryPort {

    /** 按主键查询未删除的跟进记录。 */
    Optional<FollowUpView> getFollowUp(long id);

    /** 按分页查询条件查询跟进记录列表（按跟进时间倒序、ID 倒序）。 */
    FollowUpPageView getFollowUpPage(FollowUpPageQuery query);

    /** 按业务类型与业务记录 ID 查询全部未删除跟进记录列表（按跟进时间倒序）。 */
    List<FollowUpView> listByBiz(String bizType, long bizId);

    /** 统计指定员工在给定时间区间 [startTime, endTime) 内的有效跟进次数。 */
    long countByOwnerAndTimeRange(long ownerUserId, Instant startTime, Instant endTime);

    /**
     * 供看板统计：指定时间区间内到期的跟进计划数与其中已完成的计划数（计划以跟进记录登记的下次联系时间计）。
     * 跟进记录表不自动做数据权限过滤，范围由应用层解析后传入：只统计记录人是本人、或记录人当时所属部门在给定范围内的记录。
     *
     * @param deptIds 数据范围内的部门 ID；为 null 表示全部数据，不再按记录人过滤
     */
    FollowUpPlanStatisticsView getPlanStatistics(
            Instant startTime, Instant endTime, long currentUserId, Collection<Long> deptIds);
}
