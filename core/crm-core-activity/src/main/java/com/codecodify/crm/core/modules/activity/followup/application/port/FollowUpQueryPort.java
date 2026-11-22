package com.codecodify.crm.core.modules.activity.followup.application.port;

import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpPageQuery;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpPageView;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpView;

import java.time.Instant;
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
}
