package com.codecodify.crm.core.modules.receipt.payment.application;

import com.codecodify.crm.core.modules.order.api.OrderReferenceDeleteGuard;
import com.codecodify.crm.core.modules.receipt.payment.application.port.ReceiptQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 回款与回款计划对销售订单删除或取消的保护（包内可见，对齐业务规则手册 §2.6）：
 * 销售订单名下仍有未删除的回款单或回款计划时，阻止删除或取消该订单。
 */
@Component
@RequiredArgsConstructor
class ReceiptOrderReferenceDeleteGuard implements OrderReferenceDeleteGuard {

    private final ReceiptQueryPort receiptQueries;

    @Override
    public boolean hasActiveReferenceForUpdate(long orderId) {
        return receiptQueries.existsActiveByOrderIdForUpdate(orderId);
    }
}
