package com.codecodify.crm.core.modules.order.contract.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.order.OrderErrorCodes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 同一张销售订单下的产品明细一等公民领域集合：
 * 守护“订单至少包含一条产品明细”与“同一订单内产品不重复”的不变量，并汇总明细货值小计。
 */
public final class OrderItems {

    private final List<OrderItem> items;

    private OrderItems(List<OrderItem> items) {
        this.items = items;
    }

    public static OrderItems of(Collection<OrderItem> rawItems) {
        if (rawItems == null || rawItems.isEmpty()) {
            throw new BusinessException(OrderErrorCodes.ORDER_ITEMS_REQUIRED);
        }
        Set<Long> seenProductIds = new HashSet<>();
        for (OrderItem item : rawItems) {
            Objects.requireNonNull(item, "OrderItem 不能为空");
            if (!seenProductIds.add(item.productId())) {
                throw new BusinessException(OrderErrorCodes.ORDER_ITEM_DUPLICATE_PRODUCT);
            }
        }
        return new OrderItems(List.copyOf(rawItems));
    }

    public List<OrderItem> asList() {
        return items;
    }

    /** 汇总所有明细行的货值小计之和（{@code DECIMAL(18,4)}）。 */
    public BigDecimal itemsTotalAmount() {
        BigDecimal sum = OrderTermsAndPricing.ZERO_AMOUNT;
        for (OrderItem item : items) {
            sum = sum.add(item.totalPrice());
        }
        return sum.setScale(4, RoundingMode.HALF_UP);
    }
}
