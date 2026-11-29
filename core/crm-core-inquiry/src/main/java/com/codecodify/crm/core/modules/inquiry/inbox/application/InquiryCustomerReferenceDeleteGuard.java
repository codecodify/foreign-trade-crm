package com.codecodify.crm.core.modules.inquiry.inbox.application;

import com.codecodify.crm.core.modules.customer.api.CustomerReferenceDeleteGuard;
import com.codecodify.crm.core.modules.inquiry.inbox.application.port.InquiryQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 询盘对客户删除的保护（包内可见）：客户下仍有未删除的询盘（例如已关联到该客户的询盘）时阻止删除客户。
 */
@Component
@RequiredArgsConstructor
class InquiryCustomerReferenceDeleteGuard implements CustomerReferenceDeleteGuard {

    private final InquiryQueryPort inquiryQueries;

    @Override
    public boolean hasActiveReferenceForUpdate(long customerId) {
        return inquiryQueries.existsActiveByCustomerIdForUpdate(customerId);
    }
}
