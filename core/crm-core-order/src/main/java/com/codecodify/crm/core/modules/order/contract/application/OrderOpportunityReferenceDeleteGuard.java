package com.codecodify.crm.core.modules.order.contract.application;

import com.codecodify.crm.core.modules.opportunity.api.OpportunityReferenceDeleteGuard;
import com.codecodify.crm.core.modules.order.contract.application.port.OrderQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 销售订单对商机删除的保护（包内可见）：商机下仍有未删除的销售订单时阻止删除商机。
 */
@Component
@RequiredArgsConstructor
class OrderOpportunityReferenceDeleteGuard implements OpportunityReferenceDeleteGuard {

    private final OrderQueryPort orderQueries;

    @Override
    public boolean hasActiveReferenceForUpdate(long opportunityId) {
        return orderQueries.existsActiveByOpportunityIdForUpdate(opportunityId);
    }
}
