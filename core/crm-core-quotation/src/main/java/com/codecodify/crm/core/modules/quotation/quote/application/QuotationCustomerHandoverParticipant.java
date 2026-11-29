package com.codecodify.crm.core.modules.quotation.quote.application;

import com.codecodify.crm.core.modules.customer.api.CustomerHandoverParticipant;
import com.codecodify.crm.core.modules.quotation.quote.domain.repository.QuotationRepository;
import com.codecodify.crm.core.modules.quotation.support.audit.QuotationAuditOperatorResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * 客户转移与合并时的报价单级联同步参与者（包内可见，对齐业务规则手册 §3.10）。
 */
@Component
@RequiredArgsConstructor
class QuotationCustomerHandoverParticipant implements CustomerHandoverParticipant {

    private final QuotationRepository quotationRepository;
    private final QuotationAuditOperatorResolver operatorResolver;
    private final Clock clock;

    @Override
    public String bizType() {
        return QuotationAccessAuthorizer.BIZ_TYPE_QUOTATION;
    }

    @Override
    public void onCustomerTransferred(long customerId, Long fromUserId, long toUserId, Long toDeptId) {
        quotationRepository.transferQuotationsByCustomer(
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
        quotationRepository.rebindCustomerQuotations(
                sourceCustomerId,
                targetCustomerId,
                targetOwnerUserId,
                targetDeptId,
                operatorResolver.resolve(),
                clock.instant());
    }
}
