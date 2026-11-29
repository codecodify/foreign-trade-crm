package com.codecodify.crm.core.modules.lead.lead.application;

import com.codecodify.crm.core.modules.customer.api.CustomerHandoverParticipant;
import com.codecodify.crm.core.modules.lead.lead.domain.repository.LeadRepository;
import com.codecodify.crm.core.modules.lead.support.audit.LeadAuditOperatorResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * 客户合并时的线索级联同步参与者（包内可见）：
 * 重复客户合并时，同事务把已转化为源客户的线索改挂到保留主客户名下，负责人一并改为目标客户负责人，
 * 避免源客户被删除后这些线索指向一条已不存在的客户。
 * 客户负责人转移时不处理：已转化的线索是终态记录，不随客户转移。
 */
@Component
@RequiredArgsConstructor
class LeadCustomerHandoverParticipant implements CustomerHandoverParticipant {

    private final LeadRepository leadRepository;
    private final LeadAuditOperatorResolver operatorResolver;
    private final Clock clock;

    @Override
    public String bizType() {
        return LeadAccessAuthorizer.BIZ_TYPE_LEAD;
    }

    @Override
    public void onCustomerTransferred(long customerId, Long fromUserId, long toUserId, Long toDeptId) {
        // 已转化的线索不随客户转移，这里不做任何处理
    }

    @Override
    public void onCustomerMerged(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId) {
        leadRepository.rebindCustomerLeads(
                sourceCustomerId,
                targetCustomerId,
                targetOwnerUserId,
                targetDeptId,
                operatorResolver.resolve(),
                clock.instant());
    }
}
