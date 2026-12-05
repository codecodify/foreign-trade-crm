package com.codecodify.crm.core.modules.opportunity.pipeline.application.port;

import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityItemView;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityPageQuery;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityPageView;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityStatisticsView;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityView;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 外贸商机与意向产品明细只读查询端口。
 */
public interface OpportunityQueryPort {

    /** 按主键查询单条未删除商机视图。 */
    Optional<OpportunityView> getOpportunity(long id);

    /** 分页查询商机列表（受部门数据权限拦截器约束）。 */
    OpportunityPageView getOpportunityPage(OpportunityPageQuery query);

    /** 查询指定商机名下的全部未删除意向产品明细。 */
    List<OpportunityItemView> listItemsByOpportunityId(long opportunityId);

    /** 批量查询多个商机名下的意向产品明细。 */
    Map<Long, List<OpportunityItemView>> findItemsByOpportunityIds(Collection<Long> opportunityIds);

    /** 统计指定负责人名下超过停滞阈值时间未产生有效活动的进行中商机数量。 */
    long countStagnantOpportunities(long ownerUserId, Instant stagnantThresholdTime);

    /** 分页查询指定负责人名下超过停滞阈值时间未产生有效活动的进行中商机列表。 */
    OpportunityPageView getStagnantOpportunityPage(
            long ownerUserId,
            Instant stagnantThresholdTime,
            int pageNo,
            int pageSize);

    /** 加锁查询指定客户名下是否仍存在未删除的商机（供删除客户前的关联检查使用）。 */
    boolean existsActiveByCustomerIdForUpdate(long customerId);

    /** 加锁查询指定产品是否仍被未删除的商机产品明细引用（供删除产品前的关联检查使用）。 */
    boolean existsActiveItemByProductIdForUpdate(long productId);

    /** 汇总进行中商机的阶段漏斗与指定时间区间内的赢单输单数量（供看板统计，受数据权限拦截器按当前用户范围过滤）。 */
    OpportunityStatisticsView getStatistics(Instant startTime, Instant endTime);
}
