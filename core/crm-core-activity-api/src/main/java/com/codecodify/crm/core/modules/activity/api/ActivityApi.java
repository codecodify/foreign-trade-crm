package com.codecodify.crm.core.modules.activity.api;

import com.codecodify.crm.core.modules.activity.api.dto.FollowUpDto;
import com.codecodify.crm.core.modules.activity.api.dto.FollowUpStatisticsDto;

import java.time.Instant;
import java.util.List;

/**
 * 跨模块跟进记录查询、线索转化跟进迁移与员工跟进量统计接口。
 */
public interface ActivityApi {

    /**
     * 按业务类型与业务记录 ID 查询未删除的跟进记录列表（按跟进时间倒序）。
     *
     * @param bizType 业务类型（如 customer / lead / opportunity），为 null 或空白时返回空列表
     * @param bizId   业务记录 ID，小于等于 0 时返回空列表
     * @return 只读跟进记录列表
     */
    List<FollowUpDto> listFollowUpsByBiz(String bizType, long bizId);

    /**
     * 线索转化为客户（或业务单据归并）时，将源业务对象名下的全部未删除跟进记录迁移并绑定至目标业务对象及客户名下。
     *
     * @param sourceBizType    源业务类型（如 "lead"）
     * @param sourceBizId      源业务记录 ID
     * @param targetBizType    目标业务类型（如 "customer"）
     * @param targetBizId      目标业务记录 ID
     * @param targetCustomerId 目标归属客户 ID（可为 null）
     * @return 实际迁移的跟进记录条数
     */
    int migrateFollowUps(String sourceBizType, long sourceBizId,
                         String targetBizType, long targetBizId, Long targetCustomerId);

    /**
     * 统计指定员工在给定时间区间 [startTime, endTime) 内创建的有效跟进次数（供看板统计使用）。
     */
    long countFollowUpsByOwner(long ownerUserId, Instant startTime, Instant endTime);

    /**
     * 供看板统计：指定时间区间 [startTime, endTime) 内到期的跟进计划数与其中已完成的计划数。
     * 跟进记录表不会由数据权限拦截器自动过滤，这里按当前登录用户在 {@code activity:follow-up:query} 下的数据范围显式限定：
     * 记录人是本人，或记录人当时的所属部门在范围内；不具备该功能权限时抛出访问拒绝。
     *
     * @param startTime 区间开始（含）
     * @param endTime   区间结束（不含），必须晚于 startTime
     */
    FollowUpStatisticsDto getFollowUpStatistics(Instant startTime, Instant endTime);

    /**
     * 在调用方写事务内加锁检查指定业务对象（{@code bizType + bizId}，如 {@code "lead"}、{@code "opportunity"}）
     * 名下是否仍存在未删除的跟进记录或待办任务。
     * <p>供上游业务模块在删除单据（已持有该单据行锁）前调用，防止删除仍挂有跟进或待办的记录。
     * 必须在写事务内调用（{@code Propagation.MANDATORY}）。
     */
    default boolean hasActiveBizReferenceForUpdate(String bizType, long bizId) {
        throw new UnsupportedOperationException("hasActiveBizReferenceForUpdate 未实现");
    }
}
