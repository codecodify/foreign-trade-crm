package com.codecodify.crm.core.modules.quotation.quote.application;

import com.codecodify.crm.core.modules.customer.api.CustomerReferenceDeleteGuard;
import com.codecodify.crm.core.modules.quotation.quote.application.port.QuotationQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 报价单对客户删除的保护（包内可见）：客户下仍有未删除的报价单或形式发票（PI）时阻止删除客户。
 */
@Component
@RequiredArgsConstructor
class QuotationCustomerReferenceDeleteGuard implements CustomerReferenceDeleteGuard {

    private final QuotationQueryPort quotationQueries;

    @Override
    public boolean hasActiveReferenceForUpdate(long customerId) {
        return quotationQueries.existsActiveByCustomerIdForUpdate(customerId);
    }
}
