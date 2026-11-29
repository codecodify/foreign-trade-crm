package com.codecodify.crm.core.modules.order.contract.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderView;
import com.codecodify.crm.core.modules.order.contract.domain.model.Order;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderApprovalStatus;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderFulfillmentStatus;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderIncoterm;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderOwnership;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderTermsAndPricing;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 外贸销售订单与合同表（{@code crm_order}）持久化实体。
 */
@Getter
@Setter
@TableName("crm_order")
public class OrderPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String orderNo;
    private String title;
    private Long customerId;
    private Long opportunityId;
    private Long quotationId;
    private Long contactId;
    private String currency;
    private BigDecimal exchangeRate;
    private String incoterm;
    private String paymentTerms;
    private LocalDate orderDate;
    private LocalDate deliveryDate;
    private BigDecimal discountPercent;
    private BigDecimal freightAmount;
    private BigDecimal insuranceAmount;
    private BigDecimal itemsTotalAmount;
    private BigDecimal totalAmount;
    private Integer approvalStatus;
    private Integer fulfillmentStatus;
    private Integer locked;
    private String rejectReason;
    private String cancelReason;
    private Long approverUserId;
    private Instant approveTime;
    private Instant confirmTime;
    private Instant completeTime;
    private Instant cancelTime;
    private Long ownerUserId;
    private Long deptId;
    private Long performanceOwnerUserId;
    private Long performanceDeptId;
    private String remark;
    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;
    private Long deletedMillis;

    public OrderPO() {
    }

    static OrderPO fromNew(Order order, long operator, Instant now) {
        OrderPO po = new OrderPO();
        po.setOrderNo(order.orderNo());
        po.setTitle(order.title());
        po.setCustomerId(order.customerId());
        po.setOpportunityId(order.opportunityId());
        po.setQuotationId(order.quotationId());
        po.setContactId(order.contactId());
        po.setCurrency(order.currency());
        po.setExchangeRate(order.exchangeRate());
        po.setIncoterm(order.incoterm().name());
        po.setPaymentTerms(order.paymentTerms());
        po.setOrderDate(order.orderDate());
        po.setDeliveryDate(order.deliveryDate());
        po.setDiscountPercent(order.discountPercent());
        po.setFreightAmount(order.freightAmount());
        po.setInsuranceAmount(order.insuranceAmount());
        po.setItemsTotalAmount(order.itemsTotalAmount());
        po.setTotalAmount(order.totalAmount());
        po.setApprovalStatus(order.approvalStatus().code());
        po.setFulfillmentStatus(order.fulfillmentStatus().code());
        po.setLocked(order.locked() ? 1 : 0);
        po.setRejectReason(order.rejectReason());
        po.setCancelReason(order.cancelReason());
        po.setApproverUserId(order.approverUserId());
        po.setApproveTime(order.approveTime());
        po.setConfirmTime(order.confirmTime());
        po.setCompleteTime(order.completeTime());
        po.setCancelTime(order.cancelTime());
        po.setOwnerUserId(order.ownerUserId());
        po.setDeptId(order.deptId());
        po.setPerformanceOwnerUserId(order.performanceOwnerUserId());
        po.setPerformanceDeptId(order.performanceDeptId());
        po.setRemark(order.remark());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    Order toDomain() {
        OrderTermsAndPricing termsAndPricing = new OrderTermsAndPricing(
                currency,
                exchangeRate,
                OrderIncoterm.fromCode(incoterm),
                paymentTerms,
                orderDate,
                deliveryDate,
                discountPercent,
                freightAmount,
                insuranceAmount,
                itemsTotalAmount,
                totalAmount);
        OrderOwnership ownership = new OrderOwnership(
                ownerUserId,
                deptId,
                performanceOwnerUserId,
                performanceDeptId);
        return Order.restore(
                id,
                orderNo,
                title,
                customerId,
                opportunityId,
                quotationId,
                contactId,
                termsAndPricing,
                OrderApprovalStatus.fromCode(approvalStatus),
                OrderFulfillmentStatus.fromCode(fulfillmentStatus),
                locked != null && locked != 0,
                rejectReason,
                cancelReason,
                approverUserId,
                approveTime,
                confirmTime,
                completeTime,
                cancelTime,
                ownership,
                remark);
    }

    OrderView toView() {
        return new OrderView(
                id,
                orderNo,
                title,
                customerId,
                null,
                opportunityId,
                quotationId,
                contactId,
                currency,
                exchangeRate,
                incoterm,
                paymentTerms,
                orderDate,
                deliveryDate,
                discountPercent,
                freightAmount,
                insuranceAmount,
                itemsTotalAmount,
                totalAmount,
                approvalStatus,
                fulfillmentStatus,
                locked != null && locked != 0,
                rejectReason,
                cancelReason,
                approverUserId,
                approveTime,
                confirmTime,
                completeTime,
                cancelTime,
                ownerUserId,
                null,
                deptId,
                performanceOwnerUserId,
                null,
                performanceDeptId,
                remark,
                List.of(),
                createTime);
    }
}
