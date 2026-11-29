package com.codecodify.crm.core.modules.order.contract.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderItemView;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderItem;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 销售订单产品明细表（{@code crm_order_item}）持久化实体。
 */
@Getter
@Setter
@TableName("crm_order_item")
public class OrderItemPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long orderId;
    private Long productId;
    private String sku;
    private String productName;
    private String unit;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal totalPrice;
    private String remark;
    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;
    private Long deletedMillis;

    public OrderItemPO() {
    }

    static OrderItemPO fromNew(long orderId, OrderItem item, long operator, Instant now) {
        OrderItemPO po = new OrderItemPO();
        po.setOrderId(orderId);
        po.setProductId(item.productId());
        po.setSku(item.sku());
        po.setProductName(item.productName());
        po.setUnit(item.unit());
        po.setQuantity(item.quantity());
        po.setUnitPrice(item.unitPrice());
        po.setTotalPrice(item.totalPrice());
        po.setRemark(item.remark());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    OrderItemView toView() {
        return new OrderItemView(
                id,
                orderId,
                productId,
                sku,
                productName,
                unit,
                quantity,
                unitPrice,
                totalPrice,
                remark);
    }
}
