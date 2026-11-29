package com.codecodify.crm.core.modules.quotation.quote.application;

import com.codecodify.crm.core.modules.opportunity.api.OpportunityReferenceDeleteGuard;
import com.codecodify.crm.core.modules.quotation.quote.application.port.QuotationQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 报价单对商机删除的保护（包内可见）：商机仍被未删除的报价单或形式发票（PI）引用时阻止删除商机。
 */
@Component
@RequiredArgsConstructor
class QuotationOpportunityReferenceDeleteGuard implements OpportunityReferenceDeleteGuard {

    private final QuotationQueryPort quotationQueries;

    @Override
    public boolean hasActiveReferenceForUpdate(long opportunityId) {
        return quotationQueries.existsActiveByOpportunityIdForUpdate(opportunityId);
    }
}
