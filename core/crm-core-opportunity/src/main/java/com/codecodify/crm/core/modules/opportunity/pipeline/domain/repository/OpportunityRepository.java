package com.codecodify.crm.core.modules.opportunity.pipeline.domain.repository;

import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.Opportunity;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.OpportunityItems;

import java.time.Instant;
import java.util.Optional;

/**
 * 外贸商机（{@link Opportunity}）领域仓储接口。
 */
public interface OpportunityRepository {

    /** 按主键加行锁（{@code SELECT ... FOR UPDATE}）加载未删除的商机聚合。 */
    Optional<Opportunity> lockById(long id);

    /** 插入新商机并返回生成的雪花主键 ID。 */
    long create(Opportunity opportunity, long operator, Instant now);

    /** 按商机聚合登记的变更集更新持久化行。 */
    boolean update(Opportunity opportunity, long operator, Instant now);

    /** 整组替换指定商机名下的意向产品明细。 */
    void replaceItems(long opportunityId, OpportunityItems items, long operator, Instant now);

    /** 客户转移事务内级联移交该客户名下原负责人的进行中商机。 */
    int transferOpenOpportunitiesByCustomer(
            long customerId,
            Long fromUserId,
            long toUserId,
            Long toDeptId,
            long operator,
            Instant now);

    /** 重复客户合并事务内将被合并源客户名下的商机归并到保留主客户名下。 */
    int rebindCustomerOpportunities(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId,
            long operator,
            Instant now);

    /** 逻辑删除指定商机及其产品明细。 */
    boolean delete(long id, long operator, Instant now);
}
