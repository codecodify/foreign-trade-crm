package com.codecodify.crm.core.modules.order.contract.adapter.api;

import com.codecodify.crm.core.modules.order.api.OrderApi;
import com.codecodify.crm.core.modules.order.api.dto.OrderDto;
import com.codecodify.crm.core.modules.order.api.dto.OrderItemDto;
import com.codecodify.crm.core.modules.order.api.dto.OrderStatisticsDto;
import com.codecodify.crm.core.modules.order.contract.application.OrderApplicationService;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderItemView;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderStatisticsView;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Order 对外公开 Java 接口实现，仅调用本模块应用服务与 DTO。
 */
@Service
@RequiredArgsConstructor
public class OrderApiImpl implements OrderApi {

    private final OrderApplicationService orderService;

    @Override
    public Optional<OrderDto> getOrder(long id) {
        return orderService.getOrderRaw(id).map(OrderApiImpl::toDto);
    }

    @Override
    public Optional<OrderDto> lockOrder(long id) {
        return orderService.lockOrderRaw(id).map(OrderApiImpl::toDto);
    }

    @Override
    public OrderStatisticsDto getStatistics(Instant startTime, Instant endTime, int rankingLimit) {
        OrderStatisticsView view = orderService.getStatisticsRaw(startTime, endTime, rankingLimit);
        return new OrderStatisticsDto(
                view.periodApprovedOrders().stream()
                        .map(item -> new OrderStatisticsDto.CurrencyAmount(
                                item.currency(), item.count(), item.amount(), item.mainCurrencyAmount()))
                        .toList(),
                view.outstandingApprovedOrders().stream()
                        .map(item -> new OrderStatisticsDto.CurrencyAmount(
                                item.currency(), item.count(), item.amount(), item.mainCurrencyAmount()))
                        .toList(),
                view.orderAmountRanking().stream()
                        .map(item -> new OrderStatisticsDto.OwnerAmount(
                                item.ownerUserId(), item.count(), item.mainCurrencyAmount()))
                        .toList(),
                view.performanceDeptAmounts().stream()
                        .map(item -> new OrderStatisticsDto.DeptAmount(
                                item.deptId(), item.count(), item.mainCurrencyAmount()))
                        .toList());
    }

    private static OrderDto toDto(OrderView view) {
        List<OrderItemDto> items = view.items().stream()
                .map(OrderApiImpl::toItemDto)
                .toList();
        return new OrderDto(
                view.id(),
                view.orderNo(),
                view.title(),
                view.customerId(),
                view.opportunityId(),
                view.quotationId(),
                view.contactId(),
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
                view.approveTime(),
                view.confirmTime(),
                view.completeTime(),
                view.ownerUserId(),
                view.deptId(),
                view.performanceOwnerUserId(),
                view.performanceDeptId(),
                view.remark(),
                items,
                view.createTime());
    }

    private static OrderItemDto toItemDto(OrderItemView item) {
        return new OrderItemDto(
                item.id(),
                item.orderId(),
                item.productId(),
                item.sku(),
                item.productName(),
                item.unit(),
                item.quantity(),
                item.unitPrice(),
                item.totalPrice(),
                item.remark());
    }
}
