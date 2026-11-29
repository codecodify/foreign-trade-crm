package com.codecodify.crm.core.modules.order.contract.application;

import com.codecodify.crm.core.modules.order.contract.application.port.OrderQueryPort;
import com.codecodify.crm.core.modules.product.api.ProductReferenceDeleteGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 销售订单产品明细对产品删除的保护（包内可见）：仍有未删除的订单产品明细引用该产品时阻止删除产品。
 */
@Component
@RequiredArgsConstructor
class OrderProductReferenceDeleteGuard implements ProductReferenceDeleteGuard {

    private final OrderQueryPort orderQueries;

    @Override
    public boolean hasActiveReferenceForUpdate(long productId) {
        return orderQueries.existsActiveItemByProductIdForUpdate(productId);
    }
}
