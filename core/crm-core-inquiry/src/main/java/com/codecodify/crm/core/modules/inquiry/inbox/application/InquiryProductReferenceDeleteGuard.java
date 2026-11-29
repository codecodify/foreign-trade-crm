package com.codecodify.crm.core.modules.inquiry.inbox.application;

import com.codecodify.crm.core.modules.inquiry.inbox.application.port.InquiryQueryPort;
import com.codecodify.crm.core.modules.product.api.ProductReferenceDeleteGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 询盘对产品删除的保护（包内可见）：仍有未删除的询盘引用该产品（{@code product_id}）时阻止删除产品。
 */
@Component
@RequiredArgsConstructor
class InquiryProductReferenceDeleteGuard implements ProductReferenceDeleteGuard {

    private final InquiryQueryPort inquiryQueries;

    @Override
    public boolean hasActiveReferenceForUpdate(long productId) {
        return inquiryQueries.existsActiveByProductIdForUpdate(productId);
    }
}
