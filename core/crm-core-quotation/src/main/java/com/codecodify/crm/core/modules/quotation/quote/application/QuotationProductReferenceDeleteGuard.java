package com.codecodify.crm.core.modules.quotation.quote.application;

import com.codecodify.crm.core.modules.product.api.ProductReferenceDeleteGuard;
import com.codecodify.crm.core.modules.quotation.quote.application.port.QuotationQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 报价单明细对产品删除的保护（包内可见）：产品仍被未删除的报价单产品明细引用时阻止删除产品。
 */
@Component
@RequiredArgsConstructor
class QuotationProductReferenceDeleteGuard implements ProductReferenceDeleteGuard {

    private final QuotationQueryPort quotationQueries;

    @Override
    public boolean hasActiveReferenceForUpdate(long productId) {
        return quotationQueries.existsActiveItemByProductIdForUpdate(productId);
    }
}
