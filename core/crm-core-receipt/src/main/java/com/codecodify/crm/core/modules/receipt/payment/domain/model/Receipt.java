package com.codecodify.crm.core.modules.receipt.payment.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.receipt.ReceiptErrorCodes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * 外贸销售回款单（{@code crm_receipt}）聚合根：
 * <ul>
 *     <li>组合 {@link ReceiptAmounts}（币种、到账汇率、回款冲抵金额、银行手续费与实收净额）</li>
 *     <li>组合 {@link ReceiptStatus}（草稿/审批中/已通过/已驳回）</li>
 *     <li>守护“审批通过（{@code APPROVED}）后严禁修改、撤回或删除”的不变量（对齐业务规则手册 §2.7）</li>
 * </ul>
 */
public final class Receipt {

    public enum Change {
        PLAN_ID,
        PAYMENT_TYPE,
        PAYMENT_METHOD,
        AMOUNTS,
        RECEIPT_DATE,
        BANK_REFERENCE,
        STATUS,
        REJECT_REASON,
        APPROVER,
        REMARK
    }

    private final Long id;
    private final String receiptNo;
    private final long customerId;
    private final long orderId;
    private Long planId;
    private ReceiptPaymentType paymentType;
    private ReceiptPaymentMethod paymentMethod;
    private ReceiptAmounts amounts;
    private LocalDate receiptDate;
    private String bankReference;
    private ReceiptStatus status;
    private String rejectReason;
    private Long approverUserId;
    private Instant approveTime;
    private final long ownerUserId;
    private final Long deptId;
    private String remark;
    private final EnumSet<Change> changes = EnumSet.noneOf(Change.class);

    private Receipt(
            Long id,
            String receiptNo,
            long customerId,
            long orderId,
            Long planId,
            ReceiptPaymentType paymentType,
            ReceiptPaymentMethod paymentMethod,
            ReceiptAmounts amounts,
            LocalDate receiptDate,
            String bankReference,
            ReceiptStatus status,
            String rejectReason,
            Long approverUserId,
            Instant approveTime,
            long ownerUserId,
            Long deptId,
            String remark) {
        if (id != null && id <= 0L) {
            throw new InvalidParameterException("回款单 id 必须大于 0");
        }
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if (orderId <= 0L) {
            throw new InvalidParameterException("orderId 必须大于 0");
        }
        if (planId != null && planId <= 0L) {
            throw new InvalidParameterException("关联回款计划 planId 必须大于 0");
        }
        if (ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        if (deptId != null && deptId <= 0L) {
            throw new InvalidParameterException("deptId 必须大于 0");
        }
        this.id = id;
        this.receiptNo = normalizeReceiptNo(receiptNo);
        this.customerId = customerId;
        this.orderId = orderId;
        this.planId = planId;
        this.paymentType = Objects.requireNonNull(paymentType, "paymentType 不能为空");
        this.paymentMethod = Objects.requireNonNull(paymentMethod, "paymentMethod 不能为空");
        this.amounts = Objects.requireNonNull(amounts, "amounts 不能为空");
        this.receiptDate = Objects.requireNonNull(receiptDate, "到账日期 receiptDate 不能为空");
        this.bankReference = normalizeBankReference(bankReference);
        this.status = Objects.requireNonNull(status, "status 不能为空");
        this.rejectReason = rejectReason;
        this.approverUserId = approverUserId;
        this.approveTime = approveTime;
        this.ownerUserId = ownerUserId;
        this.deptId = deptId;
        this.remark = normalizeRemark(remark);
    }

    public static Receipt createDraft(
            String receiptNo,
            long customerId,
            long orderId,
            Long planId,
            ReceiptPaymentType paymentType,
            ReceiptPaymentMethod paymentMethod,
            ReceiptAmounts amounts,
            LocalDate receiptDate,
            String bankReference,
            long ownerUserId,
            Long deptId,
            String remark) {
        return new Receipt(
                null,
                receiptNo,
                customerId,
                orderId,
                planId,
                paymentType,
                paymentMethod,
                amounts,
                receiptDate,
                bankReference,
                ReceiptStatus.DRAFT,
                null,
                null,
                null,
                ownerUserId,
                deptId,
                remark);
    }

    public static Receipt restore(
            long id,
            String receiptNo,
            long customerId,
            long orderId,
            Long planId,
            ReceiptPaymentType paymentType,
            ReceiptPaymentMethod paymentMethod,
            ReceiptAmounts amounts,
            LocalDate receiptDate,
            String bankReference,
            ReceiptStatus status,
            String rejectReason,
            Long approverUserId,
            Instant approveTime,
            long ownerUserId,
            Long deptId,
            String remark) {
        return new Receipt(
                id,
                receiptNo,
                customerId,
                orderId,
                planId,
                paymentType,
                paymentMethod,
                amounts,
                receiptDate,
                bankReference,
                status,
                rejectReason,
                approverUserId,
                approveTime,
                ownerUserId,
                deptId,
                remark);
    }

    /** 修改草稿或已驳回状态的回款单（若原本为已驳回，修改保存后自动回到草稿；已审批通过严禁修改）。 */
    public void updateDraftOrRejected(
            Long newPlanId,
            ReceiptPaymentType newPaymentType,
            ReceiptPaymentMethod newPaymentMethod,
            ReceiptAmounts newAmounts,
            LocalDate newReceiptDate,
            String newBankReference,
            String newRemark) {
        this.status.assertEditable();
        if (newPlanId != null && newPlanId <= 0L) {
            throw new InvalidParameterException("关联回款计划 planId 必须大于 0");
        }
        Objects.requireNonNull(newPaymentType, "paymentType 不能为空");
        Objects.requireNonNull(newPaymentMethod, "paymentMethod 不能为空");
        Objects.requireNonNull(newAmounts, "amounts 不能为空");
        Objects.requireNonNull(newReceiptDate, "receiptDate 不能为空");
        String normBankRef = normalizeBankReference(newBankReference);
        String normRemark = normalizeRemark(newRemark);

        if (!Objects.equals(this.planId, newPlanId)) {
            this.planId = newPlanId;
            this.changes.add(Change.PLAN_ID);
        }
        if (this.paymentType != newPaymentType) {
            this.paymentType = newPaymentType;
            this.changes.add(Change.PAYMENT_TYPE);
        }
        if (this.paymentMethod != newPaymentMethod) {
            this.paymentMethod = newPaymentMethod;
            this.changes.add(Change.PAYMENT_METHOD);
        }
        if (!Objects.equals(this.amounts, newAmounts)) {
            this.amounts = newAmounts;
            this.changes.add(Change.AMOUNTS);
        }
        if (!Objects.equals(this.receiptDate, newReceiptDate)) {
            this.receiptDate = newReceiptDate;
            this.changes.add(Change.RECEIPT_DATE);
        }
        if (!Objects.equals(this.bankReference, normBankRef)) {
            this.bankReference = normBankRef;
            this.changes.add(Change.BANK_REFERENCE);
        }
        if (!Objects.equals(this.remark, normRemark)) {
            this.remark = normRemark;
            this.changes.add(Change.REMARK);
        }
        if (this.status == ReceiptStatus.REJECTED) {
            this.status = ReceiptStatus.DRAFT;
            this.rejectReason = null;
            this.changes.add(Change.STATUS);
            this.changes.add(Change.REJECT_REASON);
        }
    }

    /** 提交回款单进入审批中状态。 */
    public void submit() {
        this.status.assertSubmittable();
        this.status = ReceiptStatus.PENDING_APPROVAL;
        this.changes.add(Change.STATUS);
        if (this.rejectReason != null) {
            this.rejectReason = null;
            this.changes.add(Change.REJECT_REASON);
        }
    }

    /** 财务、主管或老板审批通过回款单（审批通过后终态锁定）。 */
    public void approve(long approverId, Instant now) {
        if (approverId <= 0L) {
            throw new InvalidParameterException("approverId 必须大于 0");
        }
        Objects.requireNonNull(now, "approveTime 不能为空");
        this.status.assertPendingApproval();
        this.status = ReceiptStatus.APPROVED;
        this.approverUserId = approverId;
        this.approveTime = now;
        this.rejectReason = null;
        this.changes.add(Change.STATUS);
        this.changes.add(Change.APPROVER);
        this.changes.add(Change.REJECT_REASON);
    }

    /** 审批驳回回款单（必填驳回原因）。 */
    public void reject(long approverId, String reason, Instant now) {
        if (approverId <= 0L) {
            throw new InvalidParameterException("approverId 必须大于 0");
        }
        Objects.requireNonNull(now, "approveTime 不能为空");
        this.status.assertPendingApproval();
        if (reason == null || reason.isBlank()) {
            throw new BusinessException(ReceiptErrorCodes.RECEIPT_REJECT_REASON_REQUIRED);
        }
        String trimmed = reason.trim();
        if (trimmed.length() > 255) {
            throw new InvalidParameterException("驳回原因长度不能超过 255 个字符");
        }
        this.status = ReceiptStatus.REJECTED;
        this.rejectReason = trimmed;
        this.approverUserId = approverId;
        this.approveTime = now;
        this.changes.add(Change.STATUS);
        this.changes.add(Change.REJECT_REASON);
        this.changes.add(Change.APPROVER);
    }

    /** 将审批中状态的回款单撤回至草稿（已审批通过的回款单严禁撤回）。 */
    public void withdrawToDraft() {
        this.status.assertWithdrawable();
        this.status = ReceiptStatus.DRAFT;
        this.changes.add(Change.STATUS);
    }

    public static String normalizeReceiptNo(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("回款单编号 receiptNo 不能为空");
        }
        String trimmed = raw.trim().toUpperCase(Locale.ROOT);
        if (trimmed.length() > 64) {
            throw new InvalidParameterException("回款单编号长度不能超过 64 个字符");
        }
        return trimmed;
    }

    private static String normalizeBankReference(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > 128) {
            throw new InvalidParameterException("银行水单号长度不能超过 128 个字符");
        }
        return trimmed;
    }

    private static String normalizeRemark(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > 1_000) {
            throw new InvalidParameterException("回款备注长度不能超过 1000 个字符");
        }
        return trimmed;
    }

    public Long id() {
        return id;
    }

    public long persistedId() {
        if (id == null) {
            throw new IllegalStateException("回款单尚未持久化，无持久化 ID");
        }
        return id;
    }

    public String receiptNo() {
        return receiptNo;
    }

    public long customerId() {
        return customerId;
    }

    public long orderId() {
        return orderId;
    }

    public Long planId() {
        return planId;
    }

    public ReceiptPaymentType paymentType() {
        return paymentType;
    }

    public ReceiptPaymentMethod paymentMethod() {
        return paymentMethod;
    }

    public ReceiptAmounts amounts() {
        return amounts;
    }

    public String currency() {
        return amounts.currency();
    }

    public BigDecimal exchangeRate() {
        return amounts.exchangeRate();
    }

    public BigDecimal amount() {
        return amounts.amount();
    }

    public BigDecimal bankFeeAmount() {
        return amounts.bankFeeAmount();
    }

    public BigDecimal netReceivedAmount() {
        return amounts.netReceivedAmount();
    }

    public LocalDate receiptDate() {
        return receiptDate;
    }

    public String bankReference() {
        return bankReference;
    }

    public ReceiptStatus status() {
        return status;
    }

    public String rejectReason() {
        return rejectReason;
    }

    public Long approverUserId() {
        return approverUserId;
    }

    public Instant approveTime() {
        return approveTime;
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
