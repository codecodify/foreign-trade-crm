package com.codecodify.crm.core.modules.order.contract.application;

import com.codecodify.crm.core.modules.order.contract.application.port.OrderQueryPort;
import com.codecodify.crm.core.modules.quotation.api.QuotationReferenceDeleteGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 销售订单对报价单删除的保护（包内可见）：仍有未删除的销售订单引用该报价单时阻止删除报价单。
 */
@Component
@RequiredArgsConstructor
class OrderQuotationReferenceDeleteGuard implements QuotationReferenceDeleteGuard {

    private final OrderQueryPort orderQueries;

    @Override
    public boolean hasActiveReferenceForUpdate(long quotationId) {
        return orderQueries.existsActiveByQuotationIdForUpdate(quotationId);
    }
}
