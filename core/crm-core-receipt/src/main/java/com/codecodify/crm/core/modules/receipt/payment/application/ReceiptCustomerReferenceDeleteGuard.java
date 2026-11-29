package com.codecodify.crm.core.modules.receipt.payment.application;

import com.codecodify.crm.core.modules.customer.api.CustomerReferenceDeleteGuard;
import com.codecodify.crm.core.modules.receipt.payment.application.port.ReceiptQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 回款与回款计划对客户删除的保护（包内可见）：客户名下仍有未删除的回款单或回款计划时阻止删除客户。
 */
@Component
@RequiredArgsConstructor
class ReceiptCustomerReferenceDeleteGuard implements CustomerReferenceDeleteGuard {

    private final ReceiptQueryPort receiptQueries;

    @Override
    public boolean hasActiveReferenceForUpdate(long customerId) {
        return receiptQueries.existsActiveByCustomerIdForUpdate(customerId);
    }
}
