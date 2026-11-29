package com.codecodify.crm.core.modules.opportunity.pipeline.application;

import com.codecodify.crm.core.modules.customer.api.CustomerReferenceDeleteGuard;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.port.OpportunityQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 商机对客户删除的保护（包内可见）：客户下仍有未删除的商机时阻止删除客户。
 */
@Component
@RequiredArgsConstructor
class OpportunityCustomerReferenceDeleteGuard implements CustomerReferenceDeleteGuard {

    private final OpportunityQueryPort opportunityQueries;

    @Override
    public boolean hasActiveReferenceForUpdate(long customerId) {
        return opportunityQueries.existsActiveByCustomerIdForUpdate(customerId);
    }
}
