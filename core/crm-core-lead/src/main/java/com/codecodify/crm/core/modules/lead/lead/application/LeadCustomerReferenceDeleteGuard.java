package com.codecodify.crm.core.modules.lead.lead.application;

import com.codecodify.crm.core.modules.customer.api.CustomerReferenceDeleteGuard;
import com.codecodify.crm.core.modules.lead.lead.application.port.LeadQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 线索对客户删除的保护（包内可见）：客户下仍有未删除的线索（例如已转化为该客户的线索）时阻止删除客户。
 */
@Component
@RequiredArgsConstructor
class LeadCustomerReferenceDeleteGuard implements CustomerReferenceDeleteGuard {

    private final LeadQueryPort leadQueries;

    @Override
    public boolean hasActiveReferenceForUpdate(long customerId) {
        return leadQueries.existsActiveByCustomerIdForUpdate(customerId);
    }
}
