package com.codecodify.crm.core.modules.order.contract.adapter.web.response;

import com.codecodify.crm.core.modules.order.contract.application.dto.OrderItemView;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderView;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 外贸销售订单与合同 HTTP 响应体（所有雪花 ID 统一转为字符串防前端精度丢失）。
 */
public record OrderResponse(
        String id,
        String orderNo,
        String title,
        String customerId,
        String customerName,
        String opportunityId,
        String quotationId,
        String contactId,
        String currency,
        BigDecimal exchangeRate,
        String incoterm,
        String paymentTerms,
        LocalDate orderDate,
        LocalDate deliveryDate,
        BigDecimal discountPercent,
        BigDecimal freightAmount,
        BigDecimal insuranceAmount,
        BigDecimal itemsTotalAmount,
        BigDecimal totalAmount,
        int approvalStatus,
        int fulfillmentStatus,
        boolean locked,
        String rejectReason,
        String cancelReason,
        String approverUserId,
        Instant approveTime,
        Instant confirmTime,
        Instant completeTime,
        Instant cancelTime,
        String ownerUserId,
        String ownerUserName,
        String deptId,
        String performanceOwnerUserId,
        String performanceOwnerUserName,
        String performanceDeptId,
        String remark,
        List<ItemEntry> items,
        Instant createTime) {

    public OrderResponse {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public static OrderResponse from(OrderView view) {
        List<ItemEntry> itemEntries = view.items().stream()
                .map(ItemEntry::from)
                .toList();
        return new OrderResponse(
                Long.toString(view.id()),
                view.orderNo(),
                view.title(),
                Long.toString(view.customerId()),
                view.customerName(),
                view.opportunityId() == null ? null : Long.toString(view.opportunityId()),
                view.quotationId() == null ? null : Long.toString(view.quotationId()),
                view.contactId() == null ? null : Long.toString(view.contactId()),
                view.currency(),
                view.exchangeRate(),
                view.incoterm(),
                view.paymentTerms(),
                view.orderDate(),
                view.deliveryDate(),
                view.discountPercent(),
                view.freightAmount(),
                view.insuranceAmount(),
                view.itemsTotalAmount(),
                view.totalAmount(),
                view.approvalStatus(),
                view.fulfillmentStatus(),
                view.locked(),
                view.rejectReason(),
                view.cancelReason(),
                view.approverUserId() == null ? null : Long.toString(view.approverUserId()),
                view.approveTime(),
                view.confirmTime(),
                view.completeTime(),
                view.cancelTime(),
                Long.toString(view.ownerUserId()),
                view.ownerUserName(),
                view.deptId() == null ? null : Long.toString(view.deptId()),
                Long.toString(view.performanceOwnerUserId()),
                view.performanceOwnerUserName(),
                view.performanceDeptId() == null ? null : Long.toString(view.performanceDeptId()),
                view.remark(),
                itemEntries,
                view.createTime());
    }

    public record ItemEntry(
            String id,
            String orderId,
            String productId,
            String sku,
            String productName,
            String unit,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal totalPrice,
            String remark) {

        public static ItemEntry from(OrderItemView item) {
            return new ItemEntry(
                    Long.toString(item.id()),
                    Long.toString(item.orderId()),
                    Long.toString(item.productId()),
                    item.sku(),
                    item.productName(),
                    item.unit(),
                    item.quantity(),
                    item.unitPrice(),
                    item.totalPrice(),
                    item.remark());
        }
    }
}
