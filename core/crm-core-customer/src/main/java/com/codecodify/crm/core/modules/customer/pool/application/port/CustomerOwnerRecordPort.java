package com.codecodify.crm.core.modules.customer.pool.application.port;

import com.codecodify.crm.core.modules.customer.pool.application.dto.OwnerRecordView;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * 客户归属变更流水写入与查询端口。
 */
public interface CustomerOwnerRecordPort {

    /** 追加一条客户归属变更流水（只增不删）。 */
    void appendRecord(
            long customerId,
            int actionType,
            Long fromUserId,
            Long toUserId,
            long operatorUserId,
            String reason,
            Instant createTime);

    /** 按发生时间倒序（同毫秒按 ID 倒序）查询指定客户的归属变更流水。 */
    List<OwnerRecordView> listByCustomerId(long customerId);

    /**
     * 统计指定时间区间 [startTime, endTime) 内、动作类型在给定范围内且变更前负责人在给定用户范围内的流水数。
     *
     * @param userIds 用户范围；为 null 表示不按用户过滤
     */
    long countByFromUser(Collection<Integer> actionTypes, Instant startTime, Instant endTime, Collection<Long> userIds);

    /**
     * 统计指定时间区间 [startTime, endTime) 内、动作类型在给定范围内且变更后负责人（领取人或被分配人）在给定用户范围内的流水数。
     *
     * @param userIds 用户范围；为 null 表示不按用户过滤
     */
    long countByToUser(Collection<Integer> actionTypes, Instant startTime, Instant endTime, Collection<Long> userIds);

    /**
     * 统计指定时间区间 [startTime, endTime) 内被给定用户从公海领取、且当前已成交的客户数（按客户去重）。
     * 客户一侧的数据范围由数据权限拦截器按当前登录用户过滤。
     *
     * @param userIds 领取人范围；为 null 表示不按用户过滤
     */
    long countClaimedThenDealt(Instant startTime, Instant endTime, Collection<Long> userIds);
}
