package com.codecodify.crm.core.modules.opportunity.pipeline.application;

import com.codecodify.crm.core.modules.customer.api.CustomerHandoverParticipant;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.repository.OpportunityRepository;
import com.codecodify.crm.core.modules.opportunity.support.audit.OpportunityAuditOperatorResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * 客户转移与合并时的商机级联同步参与者（包内可见，对齐业务规则手册 §3.10）：
 * <ul>
 *     <li>客户负责人转移且勾选了 {@code "opportunity"} 时：同事务移交该客户下原负责人的进行中商机</li>
 *     <li>重复客户合并时：同事务将被合并源客户名下的商机归并到保留主客户名下</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
class OpportunityCustomerHandoverParticipant implements CustomerHandoverParticipant {

    private final OpportunityRepository opportunityRepository;
    private final OpportunityAuditOperatorResolver operatorResolver;
    private final Clock clock;

    @Override
    public String bizType() {
        return OpportunityAccessAuthorizer.BIZ_TYPE_OPPORTUNITY;
    }

    @Override
    public void onCustomerTransferred(long customerId, Long fromUserId, long toUserId, Long toDeptId) {
        opportunityRepository.transferOpenOpportunitiesByCustomer(
                customerId,
                fromUserId,
                toUserId,
                toDeptId,
                operatorResolver.resolve(),
                clock.instant());
    }

    @Override
    public void onCustomerMerged(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId) {
        opportunityRepository.rebindCustomerOpportunities(
                sourceCustomerId,
                targetCustomerId,
                targetOwnerUserId,
                targetDeptId,
                operatorResolver.resolve(),
                clock.instant());
    }
}
