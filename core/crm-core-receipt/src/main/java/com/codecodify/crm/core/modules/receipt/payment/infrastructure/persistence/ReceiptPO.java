package com.codecodify.crm.core.modules.receipt.payment.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptView;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.Receipt;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptAmounts;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPaymentMethod;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPaymentType;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptStatus;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 外贸销售回款单表（{@code crm_receipt}）持久化实体。
 */
@Getter
@Setter
@TableName("crm_receipt")
public class ReceiptPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String receiptNo;
    private Long customerId;
    private Long orderId;
    private Long planId;
    private String paymentType;
    private String paymentMethod;
    private String currency;
    private BigDecimal exchangeRate;
    private BigDecimal amount;
    private BigDecimal bankFeeAmount;
    private BigDecimal netReceivedAmount;
    private LocalDate receiptDate;
    private String bankReference;
    private Integer status;
    private String rejectReason;
    private Long approverUserId;
    private Instant approveTime;
    private Long ownerUserId;
    private Long deptId;
    private String remark;
    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;
    private Long deletedMillis;

    public ReceiptPO() {
    }

    static ReceiptPO fromNew(Receipt receipt, long operator, Instant now) {
        ReceiptPO po = new ReceiptPO();
        po.setReceiptNo(receipt.receiptNo());
        po.setCustomerId(receipt.customerId());
        po.setOrderId(receipt.orderId());
        po.setPlanId(receipt.planId());
        po.setPaymentType(receipt.paymentType().name());
        po.setPaymentMethod(receipt.paymentMethod().name());
        po.setCurrency(receipt.currency());
        po.setExchangeRate(receipt.exchangeRate());
        po.setAmount(receipt.amount());
        po.setBankFeeAmount(receipt.bankFeeAmount());
        po.setNetReceivedAmount(receipt.netReceivedAmount());
        po.setReceiptDate(receipt.receiptDate());
        po.setBankReference(receipt.bankReference());
        po.setStatus(receipt.status().code());
        po.setRejectReason(receipt.rejectReason());
        po.setApproverUserId(receipt.approverUserId());
        po.setApproveTime(receipt.approveTime());
        po.setOwnerUserId(receipt.ownerUserId());
        po.setDeptId(receipt.deptId());
        po.setRemark(receipt.remark());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    Receipt toDomain() {
        ReceiptAmounts amounts = ReceiptAmounts.of(
                currency,
                exchangeRate,
                amount,
                bankFeeAmount);
        return Receipt.restore(
                id,
                receiptNo,
                customerId,
                orderId,
                planId,
                ReceiptPaymentType.fromCode(paymentType),
                ReceiptPaymentMethod.fromCode(paymentMethod),
                amounts,
                receiptDate,
                bankReference,
                ReceiptStatus.fromCode(status),
                rejectReason,
                approverUserId,
                approveTime,
                ownerUserId,
                deptId,
                remark);
    }

    ReceiptView toView() {
        return new ReceiptView(
                id,
                receiptNo,
                customerId,
                null,
                orderId,
                planId,
                paymentType,
                paymentMethod,
                currency,
                exchangeRate,
                amount,
                bankFeeAmount,
                netReceivedAmount,
                receiptDate,
                bankReference,
                status,
                rejectReason,
                approverUserId,
                approveTime,
                ownerUserId,
                null,
                deptId,
                remark,
                createTime);
    }
}
