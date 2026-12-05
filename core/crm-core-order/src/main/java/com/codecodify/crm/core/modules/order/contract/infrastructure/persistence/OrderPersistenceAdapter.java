package com.codecodify.crm.core.modules.order.contract.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderItemView;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderPageQuery;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderPageView;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderStatisticsView;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderView;
import com.codecodify.crm.core.modules.order.contract.application.port.OrderQueryPort;
import com.codecodify.crm.core.modules.order.contract.domain.model.Order;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderItem;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderItems;
import com.codecodify.crm.core.modules.order.contract.domain.repository.OrderRepository;
import com.codecodify.crm.core.modules.order.support.persistence.OrderSqlLikes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 外贸销售订单与合同仓储与只读查询端口的 MyBatis-Plus 持久化适配器实现。
 */
@Repository
@RequiredArgsConstructor
public class OrderPersistenceAdapter implements OrderRepository, OrderQueryPort {

    private final OrderMapper orderMapper;
    private final OrderItemMapper itemMapper;

    @Override
    public Optional<Order> lockById(long id) {
        return Optional.ofNullable(orderMapper.selectByIdForUpdate(id))
                .map(OrderPO::toDomain);
    }

    @Override
    public long create(Order order, long operator, Instant now) {
        OrderPO po = OrderPO.fromNew(order, operator, now);
        orderMapper.insert(po);
        return po.getId();
    }

    @Override
    public boolean update(Order order, long operator, Instant now) {
        if (order.changes().isEmpty()) {
            return true;
        }
        LambdaUpdateWrapper<OrderPO> update = Wrappers.<OrderPO>lambdaUpdate()
                .eq(OrderPO::getId, order.persistedId());
        for (var change : order.changes()) {
            switch (change) {
                case TITLE -> update.set(OrderPO::getTitle, order.title());
                case OPPORTUNITY_ID -> update.set(OrderPO::getOpportunityId, order.opportunityId());
                case QUOTATION_ID -> update.set(OrderPO::getQuotationId, order.quotationId());
                case CONTACT_ID -> update.set(OrderPO::getContactId, order.contactId());
                case TERMS_AND_PRICING -> update
                        .set(OrderPO::getCurrency, order.currency())
                        .set(OrderPO::getExchangeRate, order.exchangeRate())
                        .set(OrderPO::getIncoterm, order.incoterm().name())
                        .set(OrderPO::getPaymentTerms, order.paymentTerms())
                        .set(OrderPO::getOrderDate, order.orderDate())
                        .set(OrderPO::getDeliveryDate, order.deliveryDate())
                        .set(OrderPO::getDiscountPercent, order.discountPercent())
                        .set(OrderPO::getFreightAmount, order.freightAmount())
                        .set(OrderPO::getInsuranceAmount, order.insuranceAmount())
                        .set(OrderPO::getItemsTotalAmount, order.itemsTotalAmount())
                        .set(OrderPO::getTotalAmount, order.totalAmount());
                case APPROVAL_STATUS -> update.set(OrderPO::getApprovalStatus, order.approvalStatus().code());
                case FULFILLMENT_STATUS -> update.set(OrderPO::getFulfillmentStatus, order.fulfillmentStatus().code());
                case LOCKED -> update.set(OrderPO::getLocked, order.locked() ? 1 : 0);
                case REJECT_REASON -> update.set(OrderPO::getRejectReason, order.rejectReason());
                case CANCEL_REASON -> update.set(OrderPO::getCancelReason, order.cancelReason());
                case APPROVER -> update
                        .set(OrderPO::getApproverUserId, order.approverUserId())
                        .set(OrderPO::getApproveTime, order.approveTime());
                case CONFIRM_TIME -> update.set(OrderPO::getConfirmTime, order.confirmTime());
                case COMPLETE_TIME -> update.set(OrderPO::getCompleteTime, order.completeTime());
                case CANCEL_TIME -> update.set(OrderPO::getCancelTime, order.cancelTime());
                case OWNERSHIP -> update
                        .set(OrderPO::getOwnerUserId, order.ownerUserId())
                        .set(OrderPO::getDeptId, order.deptId())
                        .set(OrderPO::getPerformanceOwnerUserId, order.performanceOwnerUserId())
                        .set(OrderPO::getPerformanceDeptId, order.performanceDeptId());
                case REMARK -> update.set(OrderPO::getRemark, order.remark());
            }
        }
        update.set(OrderPO::getUpdater, operator)
                .set(OrderPO::getUpdateTime, now);
        return orderMapper.update(null, update) > 0;
    }

    @Override
    public void replaceItems(long orderId, OrderItems items, long operator, Instant now) {
        itemMapper.logicalDeleteByOrderId(orderId, operator, now, now.toEpochMilli());
        for (OrderItem item : items.asList()) {
            itemMapper.insert(OrderItemPO.fromNew(orderId, item, operator, now));
        }
    }

    @Override
    public boolean existsByOrderNo(String normalizedOrderNo, Long excludeId) {
        LambdaQueryWrapper<OrderPO> query = Wrappers.<OrderPO>lambdaQuery()
                .eq(OrderPO::getOrderNo, normalizedOrderNo);
        if (excludeId != null) {
            query.ne(OrderPO::getId, excludeId);
        }
        return orderMapper.selectCount(query) > 0;
    }

    @Override
    public int transferOpenOrdersByCustomer(
            long customerId,
            Long fromUserId,
            long toUserId,
            Long toDeptId,
            long operator,
            Instant now) {
        return orderMapper.transferOpenByCustomer(
                customerId, fromUserId, toUserId, toDeptId, operator, now);
    }

    @Override
    public int rebindCustomerOrders(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId,
            long operator,
            Instant now) {
        return orderMapper.rebindCustomerOrders(
                sourceCustomerId, targetCustomerId, targetOwnerUserId, targetDeptId, operator, now);
    }

    @Override
    public boolean delete(long id, long operator, Instant now) {
        long deletedMillis = now.toEpochMilli();
        itemMapper.logicalDeleteByOrderId(id, operator, now, deletedMillis);
        return orderMapper.logicalDeleteWithAudit(id, operator, now, deletedMillis) > 0;
    }

    @Override
    public Optional<OrderView> getOrder(long id) {
        return Optional.ofNullable(orderMapper.selectRawById(id)).map(OrderPO::toView);
    }

    @Override
    public Optional<OrderView> lockOrder(long id) {
        return Optional.ofNullable(orderMapper.selectByIdForUpdate(id)).map(OrderPO::toView);
    }

    @Override
    public OrderPageView getOrderPage(OrderPageQuery request) {
        OrderPageQuery query = request == null ? OrderPageQuery.defaultQuery() : request;
        LambdaQueryWrapper<OrderPO> condition = Wrappers.<OrderPO>lambdaQuery();
        if (query.customerId() != null) {
            condition.eq(OrderPO::getCustomerId, query.customerId());
        }
        if (query.opportunityId() != null) {
            condition.eq(OrderPO::getOpportunityId, query.opportunityId());
        }
        if (query.quotationId() != null) {
            condition.eq(OrderPO::getQuotationId, query.quotationId());
        }
        if (query.approvalStatus() != null) {
            condition.eq(OrderPO::getApprovalStatus, query.approvalStatus());
        }
        if (query.fulfillmentStatus() != null) {
            condition.eq(OrderPO::getFulfillmentStatus, query.fulfillmentStatus());
        }
        if (query.ownerUserId() != null) {
            condition.eq(OrderPO::getOwnerUserId, query.ownerUserId());
        }
        String pattern = OrderSqlLikes.containsPattern(query.keyword());
        if (pattern != null) {
            condition.apply("(order_no LIKE {0} ESCAPE '\\\\' OR title LIKE {0} ESCAPE '\\\\')",
                    pattern, pattern);
        }
        condition.orderByDesc(OrderPO::getId);

        long total = orderMapper.selectCount(condition);
        if (total == 0L) {
            return new OrderPageView(0L, List.of());
        }
        Page<OrderPO> page = orderMapper.selectPage(
                Page.of(query.pageNo(), query.pageSize(), false),
                condition);
        return new OrderPageView(
                total,
                page.getRecords().stream().map(OrderPO::toView).toList());
    }

    @Override
    public List<OrderItemView> listItemsByOrderId(long orderId) {
        return itemMapper.selectByOrderId(orderId).stream()
                .map(OrderItemPO::toView)
                .toList();
    }

    @Override
    public Map<Long, List<OrderItemView>> findItemsByOrderIds(Collection<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return Map.of();
        }
        return itemMapper.selectByOrderIds(orderIds).stream()
                .map(OrderItemPO::toView)
                .collect(Collectors.groupingBy(OrderItemView::orderId));
    }

    @Override
    public boolean existsActiveByCustomerIdForUpdate(long customerId) {
        return orderMapper.selectActiveIdByCustomerIdForUpdate(customerId) != null;
    }

    @Override
    public boolean existsActiveByOpportunityIdForUpdate(long opportunityId) {
        return orderMapper.selectActiveIdByOpportunityIdForUpdate(opportunityId) != null;
    }

    @Override
    public boolean existsActiveByQuotationIdForUpdate(long quotationId) {
        return orderMapper.selectActiveIdByQuotationIdForUpdate(quotationId) != null;
    }

    @Override
    public boolean existsActiveItemByProductIdForUpdate(long productId) {
        return itemMapper.selectActiveIdByProductIdForUpdate(productId) != null;
    }

    @Override
    public OrderStatisticsView getStatistics(Instant startTime, Instant endTime, int rankingLimit) {
        return new OrderStatisticsView(
                toCurrencyAmounts(orderMapper.selectApprovedAmountRows(startTime, endTime)),
                toCurrencyAmounts(orderMapper.selectOutstandingAmountRows(endTime)),
                orderMapper.selectPerformanceRankingRows(startTime, endTime, rankingLimit).stream()
                        .map(row -> new OrderStatisticsView.OwnerAmount(
                                row.ownerUserId(), row.itemCount(), row.mainCurrencyAmount()))
                        .toList(),
                orderMapper.selectDeptAmountRows(startTime, endTime).stream()
                        .map(row -> new OrderStatisticsView.DeptAmount(
                                row.deptId(), row.itemCount(), row.mainCurrencyAmount()))
                        .toList());
    }

    private static List<OrderStatisticsView.CurrencyAmount> toCurrencyAmounts(List<OrderMapper.CurrencyAmountRow> rows) {
        return rows.stream()
                .map(row -> new OrderStatisticsView.CurrencyAmount(
                        row.currency(), row.itemCount(), row.amount(), row.mainCurrencyAmount()))
                .toList();
    }
}
