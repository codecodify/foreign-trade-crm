package com.codecodify.crm.core.modules.opportunity.pipeline.application;

import com.codecodify.crm.core.modules.product.api.ProductReferenceDeleteGuard;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.port.OpportunityQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 商机明细对产品删除的保护（包内可见）：产品仍被未删除的商机产品明细引用时阻止删除产品。
 */
@Component
@RequiredArgsConstructor
class OpportunityProductReferenceDeleteGuard implements ProductReferenceDeleteGuard {

    private final OpportunityQueryPort opportunityQueries;

    @Override
    public boolean hasActiveReferenceForUpdate(long productId) {
        return opportunityQueries.existsActiveItemByProductIdForUpdate(productId);
    }
}
