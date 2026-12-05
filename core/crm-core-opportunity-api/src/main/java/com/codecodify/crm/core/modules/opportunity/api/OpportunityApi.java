package com.codecodify.crm.core.modules.opportunity.api;

import com.codecodify.crm.core.modules.opportunity.api.dto.OpportunityDto;
import com.codecodify.crm.core.modules.opportunity.api.dto.OpportunityStatisticsDto;

import java.time.Instant;
import java.util.Optional;

/**
 * 外贸商机跨模块查询与阶段联动接口。
 * 仅返回未删除的商机记录；供下游报价单（quotation）、销售订单（order）及看板统计（statistics）模块调用。
 */
public interface OpportunityApi {

    /** 按主键查询未删除的外贸商机（含意向产品明细）；不存在或已删除时返回 {@link Optional#empty()}。 */
    Optional<OpportunityDto> getOpportunity(long id);

    /**
     * 在当前写事务内对商机行加排他锁，并校验该商机存在、未删除且归属于指定客户。
     * 供下游模块（报价单等）写入或改挂到该商机的记录之前调用：先锁商机行、再写子记录，
     * 使其与商机删除、客户转移与合并串行执行。必须在调用方的写事务内调用，事务结束前锁一直持有；
     * 加锁顺序约定为客户在前、商机次之、产品最后。
     *
     * @param opportunityId 商机 ID
     * @param customerId    期望归属的客户 ID
     */
    void validateOpportunityBelongsToCustomer(long opportunityId, long customerId);

    /**
     * 在当前写事务内将进行中的商机推进为赢单（{@code WON}，赢率 100%）；
     * 若商机已处于结束状态（赢单/输单/无效）则幂等返回。
     * <p>供下游销售订单（{@code order}）审批通过时联动调用，必须在写事务内调用（{@code Propagation.MANDATORY}）。
     */
    default void markOpportunityWonIfOpen(long opportunityId) {
        throw new UnsupportedOperationException("markOpportunityWonIfOpen 未实现");
    }

    /**
     * 供看板统计：返回当前进行中商机的阶段漏斗，以及指定时间区间 [startTime, endTime) 内结束（按 close_time）的赢单与输单数量。
     * 结果只包含当前登录用户在 {@code opportunity:opportunity:query} 数据范围内的商机；
     * 当前用户不具备该功能权限时，查询会被数据权限拦截器拒绝。
     *
     * @param startTime 区间开始（含）
     * @param endTime   区间结束（不含），必须晚于 startTime；漏斗只统计该时刻之前创建的进行中商机
     */
    default OpportunityStatisticsDto getStatistics(Instant startTime, Instant endTime) {
        throw new UnsupportedOperationException("getStatistics 未实现");
    }
}
