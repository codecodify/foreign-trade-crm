package com.codecodify.crm.core.modules.receipt.payment.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * 外贸销售订单分期回款计划（{@code crm_receipt_plan}）聚合根：
 * 保证“一个回款计划只能对应一笔有效回款单”（参照业务规则手册 §2.7），并在关联回款单审批通过时自动置为已完成。
 */
public final class ReceiptPlan {

    public static final int DEFAULT_REMIND_DAYS = 3;

    public enum Change {
        PERIOD_NO,
        PAYMENT_TYPE,
        PLANNED_AMOUNT,
        PLANNED_DATE,
        REMIND_DAYS,
        RECEIPT_ID,
        STATUS,
        REMARK
    }

    private final Long id;
    private final long customerId;
    private final long orderId;
    private int periodNo;
    private ReceiptPaymentType paymentType;
    private final String currency;
    private BigDecimal plannedAmount;
    private LocalDate plannedDate;
    private int remindDays;
    private Long receiptId;
    private ReceiptPlanStatus status;
    private final long ownerUserId;
    private final Long deptId;
    private String remark;
    private final EnumSet<Change> changes = EnumSet.noneOf(Change.class);

    private ReceiptPlan(
            Long id,
            long customerId,
            long orderId,
            int periodNo,
            ReceiptPaymentType paymentType,
            String currency,
            BigDecimal plannedAmount,
            LocalDate plannedDate,
            Integer remindDays,
            Long receiptId,
            ReceiptPlanStatus status,
            long ownerUserId,
            Long deptId,
            String remark) {
        if (id != null && id <= 0L) {
            throw new InvalidParameterException("回款计划 id 必须大于 0");
        }
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if (orderId <= 0L) {
            throw new InvalidParameterException("orderId 必须大于 0");
        }
        if (periodNo <= 0) {
            throw new InvalidParameterException("回款期数 periodNo 必须大于等于 1");
        }
        int effectiveRemindDays = remindDays != null ? remindDays : DEFAULT_REMIND_DAYS;
        if (effectiveRemindDays < 0 || effectiveRemindDays > 365) {
            throw new InvalidParameterException("提前提醒天数 remindDays 须在 0 到 365 之间");
        }
        if (receiptId != null && receiptId <= 0L) {
            throw new InvalidParameterException("关联回款单 receiptId 必须大于 0");
        }
        if (ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        if (deptId != null && deptId <= 0L) {
            throw new InvalidParameterException("deptId 必须大于 0");
        }
        this.id = id;
        this.customerId = customerId;
        this.orderId = orderId;
        this.periodNo = periodNo;
        this.paymentType = Objects.requireNonNull(paymentType, "paymentType 不能为空");
        this.currency = ReceiptAmounts.normalizeCurrency(currency);
        this.plannedAmount = ReceiptAmounts.normalizePositiveAmount("plannedAmount", plannedAmount);
        this.plannedDate = Objects.requireNonNull(plannedDate, "计划回款日期 plannedDate 不能为空");
        this.remindDays = effectiveRemindDays;
        this.receiptId = receiptId;
        this.status = Objects.requireNonNull(status, "status 不能为空");
        this.ownerUserId = ownerUserId;
        this.deptId = deptId;
        this.remark = normalizeRemark(remark);
    }

    public static ReceiptPlan create(
            long customerId,
            long orderId,
            int periodNo,
            ReceiptPaymentType paymentType,
            String currency,
            BigDecimal plannedAmount,
            LocalDate plannedDate,
            Integer remindDays,
            long ownerUserId,
            Long deptId,
            String remark) {
        return new ReceiptPlan(
                null,
                customerId,
                orderId,
                periodNo,
                paymentType,
                currency,
                plannedAmount,
                plannedDate,
                remindDays,
                null,
                ReceiptPlanStatus.PENDING,
                ownerUserId,
                deptId,
                remark);
    }

    public static ReceiptPlan restore(
            long id,
            long customerId,
            long orderId,
            int periodNo,
            ReceiptPaymentType paymentType,
            String currency,
            BigDecimal plannedAmount,
            LocalDate plannedDate,
            int remindDays,
            Long receiptId,
            ReceiptPlanStatus status,
            long ownerUserId,
            Long deptId,
            String remark) {
        return new ReceiptPlan(
                id,
                customerId,
                orderId,
                periodNo,
                paymentType,
                currency,
                plannedAmount,
                plannedDate,
                remindDays,
                receiptId,
                status,
                ownerUserId,
                deptId,
                remark);
    }

    /** 修改尚未绑定回款单且未完成的回款计划。 */
    public void update(
            int newPeriodNo,
            ReceiptPaymentType newPaymentType,
            BigDecimal newPlannedAmount,
            LocalDate newPlannedDate,
            Integer newRemindDays,
            String newRemark) {
        this.status.assertUnboundAndEditable(this.receiptId);
        if (newPeriodNo <= 0) {
            throw new InvalidParameterException("回款期数 periodNo 必须大于等于 1");
        }
        Objects.requireNonNull(newPaymentType, "paymentType 不能为空");
        BigDecimal normAmount = ReceiptAmounts.normalizePositiveAmount("plannedAmount", newPlannedAmount);
        Objects.requireNonNull(newPlannedDate, "plannedDate 不能为空");
        int effectiveRemind = newRemindDays != null ? newRemindDays : this.remindDays;
        if (effectiveRemind < 0 || effectiveRemind > 365) {
            throw new InvalidParameterException("提前提醒天数 remindDays 须在 0 到 365 之间");
        }
        String normRemark = normalizeRemark(newRemark);

        if (this.periodNo != newPeriodNo) {
            this.periodNo = newPeriodNo;
            this.changes.add(Change.PERIOD_NO);
        }
        if (this.paymentType != newPaymentType) {
            this.paymentType = newPaymentType;
            this.changes.add(Change.PAYMENT_TYPE);
        }
        if (!Objects.equals(this.plannedAmount, normAmount)) {
            this.plannedAmount = normAmount;
            this.changes.add(Change.PLANNED_AMOUNT);
        }
        if (!Objects.equals(this.plannedDate, newPlannedDate)) {
            this.plannedDate = newPlannedDate;
            this.changes.add(Change.PLANNED_DATE);
        }
        if (this.remindDays != effectiveRemind) {
            this.remindDays = effectiveRemind;
            this.changes.add(Change.REMIND_DAYS);
        }
        if (!Objects.equals(this.remark, normRemark)) {
            this.remark = normRemark;
            this.changes.add(Change.REMARK);
        }
    }

    /** 将本回款计划绑定到指定回款单（一个计划只能对应一笔回款）。 */
    public void bindReceipt(long targetReceiptId) {
        if (targetReceiptId <= 0L) {
            throw new InvalidParameterException("targetReceiptId 必须大于 0");
        }
        this.status.assertBindableTo(this.receiptId, targetReceiptId);
        if (!Objects.equals(this.receiptId, targetReceiptId)) {
            this.receiptId = targetReceiptId;
            this.changes.add(Change.RECEIPT_ID);
        }
    }

    /** 当关联回款单被驳回、解绑或删除时，释放回款计划以便重新登记回款。 */
    public void unbindReceipt() {
        if (this.receiptId != null) {
            this.receiptId = null;
            this.changes.add(Change.RECEIPT_ID);
        }
        if (this.status != ReceiptPlanStatus.PENDING) {
            this.status = ReceiptPlanStatus.PENDING;
            this.changes.add(Change.STATUS);
        }
    }

    /** 当关联回款单审批通过时，将本回款计划标记为已完成。 */
    public void markCompleted(long approvedReceiptId) {
        bindReceipt(approvedReceiptId);
        if (this.status != ReceiptPlanStatus.COMPLETED) {
            this.status = ReceiptPlanStatus.COMPLETED;
            this.changes.add(Change.STATUS);
        }
    }

    /** 校验回款计划允许被删除（未绑定有效回款单且未完成）。 */
    public void assertDeletable() {
        this.status.assertUnboundAndEditable(this.receiptId);
    }

    private static String normalizeRemark(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > 500) {
            throw new InvalidParameterException("回款计划备注长度不能超过 500 个字符");
        }
        return trimmed;
    }

    public Long id() {
        return id;
    }

    public long persistedId() {
        if (id == null) {
            throw new IllegalStateException("回款计划尚未持久化，无持久化 ID");
        }
        return id;
    }

    public long customerId() {
        return customerId;
    }

    public long orderId() {
        return orderId;
    }

    public int periodNo() {
        return periodNo;
    }

    public ReceiptPaymentType paymentType() {
        return paymentType;
    }

    public String currency() {
        return currency;
    }

    public BigDecimal plannedAmount() {
        return plannedAmount;
    }

    public LocalDate plannedDate() {
        return plannedDate;
    }

    public int remindDays() {
        return remindDays;
    }

    public Long receiptId() {
        return receiptId;
    }

    public ReceiptPlanStatus status() {
        return status;
    }

    public long ownerUserId() {
        return ownerUserId;
    }

    public Long deptId() {
        return deptId;
    }

    public String remark() {
        return remark;
    }

    public Set<Change> changes() {
        return changes.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(changes));
    }
}
