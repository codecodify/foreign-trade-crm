package com.codecodify.crm.core.modules.order.contract.application;

import com.codecodify.crm.core.modules.customer.api.CustomerReferenceDeleteGuard;
import com.codecodify.crm.core.modules.order.contract.application.port.OrderQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 销售订单对客户删除的保护（包内可见）：客户名下仍有未删除的销售订单时阻止删除客户。
 */
@Component
@RequiredArgsConstructor
class OrderCustomerReferenceDeleteGuard implements CustomerReferenceDeleteGuard {

    private final OrderQueryPort orderQueries;

    @Override
    public boolean hasActiveReferenceForUpdate(long customerId) {
        return orderQueries.existsActiveByCustomerIdForUpdate(customerId);
    }
}
