package com.codecodify.crm.core.modules.order.contract.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.order.OrderErrorCodes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * 外贸销售订单与合同（{@code crm_order}）聚合根：
 * <ul>
 *     <li>组合 {@link OrderTermsAndPricing}（币种、建单时汇率、贸易术语、付款条件、签约/交货日期、折扣、运保费与总金额）</li>
 *     <li>组合 {@link OrderOwnership}（日常处理负责人与独立业绩归属人）</li>
 *     <li>组合双状态机 {@link OrderApprovalStatus}（草稿/审批中/已通过/已驳回）与 {@link OrderFulfillmentStatus}（待确认/已确认锁定/生产中/待出运/已出运/已完成/已取消）</li>
 *     <li>守护“一旦确认锁定（{@code locked == true}）严禁再修改、撤回或删除”的不变量（对齐业务规则手册 §2.6 O-20）</li>
 * </ul>
 */
public final class Order {

    public enum Change {
        TITLE,
        OPPORTUNITY_ID,
        QUOTATION_ID,
        CONTACT_ID,
        TERMS_AND_PRICING,
        APPROVAL_STATUS,
        FULFILLMENT_STATUS,
        LOCKED,
        REJECT_REASON,
        CANCEL_REASON,
        APPROVER,
        CONFIRM_TIME,
        COMPLETE_TIME,
        CANCEL_TIME,
        OWNERSHIP,
        REMARK
    }

    private final Long id;
    private final String orderNo;
    private String title;
    private final long customerId;
    private Long opportunityId;
    private Long quotationId;
    private Long contactId;
    private OrderTermsAndPricing termsAndPricing;
    private OrderApprovalStatus approvalStatus;
    private OrderFulfillmentStatus fulfillmentStatus;
    private boolean locked;
    private String rejectReason;
    private String cancelReason;
    private Long approverUserId;
    private Instant approveTime;
    private Instant confirmTime;
    private Instant completeTime;
    private Instant cancelTime;
    private OrderOwnership ownership;
    private String remark;
    private final EnumSet<Change> changes = EnumSet.noneOf(Change.class);

    private Order(
            Long id,
            String orderNo,
            String title,
            long customerId,
            Long opportunityId,
            Long quotationId,
            Long contactId,
            OrderTermsAndPricing termsAndPricing,
            OrderApprovalStatus approvalStatus,
            OrderFulfillmentStatus fulfillmentStatus,
            boolean locked,
            String rejectReason,
            String cancelReason,
            Long approverUserId,
            Instant approveTime,
            Instant confirmTime,
            Instant completeTime,
            Instant cancelTime,
            OrderOwnership ownership,
            String remark) {
        if (id != null && id <= 0L) {
            throw new InvalidParameterException("订单 id 必须大于 0");
        }
        if (customerId <= 0L) {
            throw new InvalidParameterException("关联客户 customerId 必须大于 0");
        }
        if (opportunityId != null && opportunityId <= 0L) {
            throw new InvalidParameterException("关联商机 opportunityId 必须大于 0");
        }
        if (quotationId != null && quotationId <= 0L) {
            throw new InvalidParameterException("关联报价单 quotationId 必须大于 0");
        }
        if (contactId != null && contactId <= 0L) {
            throw new InvalidParameterException("关联联系人 contactId 必须大于 0");
        }
        this.id = id;
        this.orderNo = normalizeOrderNo(orderNo);
        this.title = normalizeTitle(title);
        this.customerId = customerId;
        this.opportunityId = opportunityId;
        this.quotationId = quotationId;
        this.contactId = contactId;
        this.termsAndPricing = Objects.requireNonNull(termsAndPricing, "termsAndPricing 不能为空");
        this.approvalStatus = Objects.requireNonNull(approvalStatus, "approvalStatus 不能为空");
        this.fulfillmentStatus = Objects.requireNonNull(fulfillmentStatus, "fulfillmentStatus 不能为空");
        this.locked = locked;
        this.rejectReason = rejectReason;
        this.cancelReason = cancelReason;
        this.approverUserId = approverUserId;
        this.approveTime = approveTime;
        this.confirmTime = confirmTime;
        this.completeTime = completeTime;
        this.cancelTime = cancelTime;
        this.ownership = Objects.requireNonNull(ownership, "ownership 不能为空");
        this.remark = normalizeRemark(remark);
    }

    /** 新建草稿状态的销售订单。 */
    public static Order createDraft(
            String orderNo,
            String title,
            long customerId,
            Long opportunityId,
            Long quotationId,
            Long contactId,
            OrderTermsAndPricing termsAndPricing,
            OrderOwnership ownership,
            String remark) {
        return new Order(
                null,
                orderNo,
                title,
                customerId,
                opportunityId,
                quotationId,
                contactId,
                termsAndPricing,
                OrderApprovalStatus.DRAFT,
                OrderFulfillmentStatus.PENDING_CONFIRM,
                false,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                ownership,
                remark);
    }

    /** 从持久化层还原订单聚合根。 */
    public static Order restore(
            long id,
            String orderNo,
            String title,
            long customerId,
            Long opportunityId,
            Long quotationId,
            Long contactId,
            OrderTermsAndPricing termsAndPricing,
            OrderApprovalStatus approvalStatus,
            OrderFulfillmentStatus fulfillmentStatus,
            boolean locked,
            String rejectReason,
            String cancelReason,
            Long approverUserId,
            Instant approveTime,
            Instant confirmTime,
            Instant completeTime,
            Instant cancelTime,
            OrderOwnership ownership,
            String remark) {
        return new Order(
                id,
                orderNo,
                title,
                customerId,
                opportunityId,
                quotationId,
                contactId,
                termsAndPricing,
                approvalStatus,
                fulfillmentStatus,
                locked,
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

    /** 修改草稿或已驳回状态的订单（若原本为已驳回，修改保存后自动回到草稿状态；已确认锁定的订单严禁修改）。 */
    public void updateDraftOrRejected(
            String newTitle,
            Long newOpportunityId,
            Long newQuotationId,
            Long newContactId,
            OrderTermsAndPricing newTermsAndPricing,
            String newRemark) {
        assertNotLocked();
        this.approvalStatus.assertEditable();
        Objects.requireNonNull(newTermsAndPricing, "newTermsAndPricing 不能为空");

        if (newTitle != null && !newTitle.isBlank()) {
            String normalizedTitle = normalizeTitle(newTitle);
            if (!Objects.equals(this.title, normalizedTitle)) {
                this.title = normalizedTitle;
                this.changes.add(Change.TITLE);
            }
        }
        if (newOpportunityId != null && newOpportunityId <= 0L) {
            throw new InvalidParameterException("关联商机 opportunityId 必须大于 0");
        }
        if (!Objects.equals(this.opportunityId, newOpportunityId)) {
            this.opportunityId = newOpportunityId;
            this.changes.add(Change.OPPORTUNITY_ID);
        }
        if (newQuotationId != null && newQuotationId <= 0L) {
            throw new InvalidParameterException("关联报价单 quotationId 必须大于 0");
        }
        if (!Objects.equals(this.quotationId, newQuotationId)) {
            this.quotationId = newQuotationId;
            this.changes.add(Change.QUOTATION_ID);
        }
        if (newContactId != null && newContactId <= 0L) {
            throw new InvalidParameterException("关联联系人 contactId 必须大于 0");
        }
        if (!Objects.equals(this.contactId, newContactId)) {
            this.contactId = newContactId;
            this.changes.add(Change.CONTACT_ID);
        }
        if (!Objects.equals(this.termsAndPricing, newTermsAndPricing)) {
            this.termsAndPricing = newTermsAndPricing;
            this.changes.add(Change.TERMS_AND_PRICING);
        }
        String normalizedRemark = normalizeRemark(newRemark);
        if (!Objects.equals(this.remark, normalizedRemark)) {
            this.remark = normalizedRemark;
            this.changes.add(Change.REMARK);
        }
        if (this.approvalStatus == OrderApprovalStatus.REJECTED) {
            this.approvalStatus = OrderApprovalStatus.DRAFT;
            this.rejectReason = null;
            this.changes.add(Change.APPROVAL_STATUS);
            this.changes.add(Change.REJECT_REASON);
        }
    }

    /** 提交订单进入审批中状态。 */
    public void submit() {
        assertNotLocked();
        this.approvalStatus.assertSubmittable();
        this.approvalStatus = OrderApprovalStatus.PENDING_APPROVAL;
        this.changes.add(Change.APPROVAL_STATUS);
        if (this.rejectReason != null) {
            this.rejectReason = null;
            this.changes.add(Change.REJECT_REASON);
        }
    }

    /** 主管或老板审批通过订单。 */
    public void approve(long approverId, Instant now) {
        if (approverId <= 0L) {
            throw new InvalidParameterException("approverId 必须大于 0");
        }
        Objects.requireNonNull(now, "approveTime 不能为空");
        this.approvalStatus.assertPendingApproval();
        this.approvalStatus = OrderApprovalStatus.APPROVED;
        this.approverUserId = approverId;
        this.approveTime = now;
        this.rejectReason = null;
        this.changes.add(Change.APPROVAL_STATUS);
        this.changes.add(Change.APPROVER);
        this.changes.add(Change.REJECT_REASON);
    }

    /** 主管或老板审批驳回订单（必填驳回原因）。 */
    public void reject(long approverId, String reason, Instant now) {
        if (approverId <= 0L) {
            throw new InvalidParameterException("approverId 必须大于 0");
        }
        Objects.requireNonNull(now, "approveTime 不能为空");
        this.approvalStatus.assertPendingApproval();
        if (reason == null || reason.isBlank()) {
            throw new BusinessException(OrderErrorCodes.ORDER_REJECT_REASON_REQUIRED);
        }
        String trimmed = reason.trim();
        if (trimmed.length() > 255) {
            throw new InvalidParameterException("驳回原因长度不能超过 255 个字符");
        }
        this.approvalStatus = OrderApprovalStatus.REJECTED;
        this.rejectReason = trimmed;
        this.approverUserId = approverId;
        this.approveTime = now;
        this.changes.add(Change.APPROVAL_STATUS);
        this.changes.add(Change.REJECT_REASON);
        this.changes.add(Change.APPROVER);
    }

    /** 将审批中或已通过但尚未确认锁定的订单撤回至草稿状态以便重新修改。 */
    public void withdrawToDraft() {
        assertNotLocked();
        this.approvalStatus.assertWithdrawable();
        this.approvalStatus = OrderApprovalStatus.DRAFT;
        this.changes.add(Change.APPROVAL_STATUS);
    }

    /** 确认并锁定已审批通过的销售订单（进入 CONFIRMED 状态且 locked = true，之后不可再编辑、撤回或删除）。 */
    public void confirmAndLock(Instant now) {
        Objects.requireNonNull(now, "confirmTime 不能为空");
        assertNotLocked();
        this.approvalStatus.assertApproved();
        this.fulfillmentStatus.assertConfirmable();
        this.fulfillmentStatus = OrderFulfillmentStatus.CONFIRMED;
        this.locked = true;
        this.confirmTime = now;
        this.changes.add(Change.FULFILLMENT_STATUS);
        this.changes.add(Change.LOCKED);
        this.changes.add(Change.CONFIRM_TIME);
    }

    /** 按外贸状态流转矩阵推进已确认订单的履约状态（生产中 -> 待出运 -> 已出运 -> 已完成）。 */
    public void advanceFulfillmentStatus(OrderFulfillmentStatus targetStatus, Instant now) {
        Objects.requireNonNull(targetStatus, "targetStatus 不能为空");
        Objects.requireNonNull(now, "now 不能为空");
        this.approvalStatus.assertApproved();
        this.fulfillmentStatus.assertTransitionTo(targetStatus);
        this.fulfillmentStatus = targetStatus;
        this.changes.add(Change.FULFILLMENT_STATUS);
        if (targetStatus == OrderFulfillmentStatus.COMPLETED) {
            this.completeTime = now;
            this.changes.add(Change.COMPLETE_TIME);
        }
    }

    /** 取消尚未完成的销售订单（必填取消原因，取消后锁定为已取消终态）。 */
    public void cancel(String reason, Instant now) {
        Objects.requireNonNull(now, "cancelTime 不能为空");
        this.fulfillmentStatus.assertCancellable();
        if (reason == null || reason.isBlank()) {
            throw new BusinessException(OrderErrorCodes.ORDER_CANCEL_REASON_REQUIRED);
        }
        String trimmed = reason.trim();
        if (trimmed.length() > 255) {
            throw new InvalidParameterException("订单取消原因长度不能超过 255 个字符");
        }
        this.fulfillmentStatus = OrderFulfillmentStatus.CANCELLED;
        this.locked = true;
        this.cancelReason = trimmed;
        this.cancelTime = now;
        this.changes.add(Change.FULFILLMENT_STATUS);
        this.changes.add(Change.LOCKED);
        this.changes.add(Change.CANCEL_REASON);
        this.changes.add(Change.CANCEL_TIME);
    }

    /** 转移订单负责人（可选是否同步转移业绩归属人）。 */
    public void transferOwnership(long targetOwnerUserId, Long targetDeptId, boolean alsoTransferPerformance) {
        OrderOwnership next = this.ownership.transferTo(targetOwnerUserId, targetDeptId, alsoTransferPerformance);
        if (!Objects.equals(this.ownership, next)) {
            this.ownership = next;
            this.changes.add(Change.OWNERSHIP);
        }
    }

    /** 校验订单当前允许被删除（未确认锁定，且处于草稿或已驳回状态）。 */
    public void assertDeletable() {
        assertNotLocked();
        this.approvalStatus.assertDeletable();
    }

    public void assertNotLocked() {
        if (this.locked || this.fulfillmentStatus != OrderFulfillmentStatus.PENDING_CONFIRM) {
            throw new BusinessException(OrderErrorCodes.ORDER_LOCKED_IMMUTABLE);
        }
    }

    public static String normalizeOrderNo(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("订单编号 orderNo 不能为空");
        }
        String trimmed = raw.trim().toUpperCase(Locale.ROOT);
        if (trimmed.length() > 64) {
            throw new InvalidParameterException("订单编号长度不能超过 64 个字符");
        }
        return trimmed;
    }

    private static String normalizeTitle(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("订单名称 title 不能为空");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 128) {
            throw new InvalidParameterException("订单名称长度不能超过 128 个字符");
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
            throw new InvalidParameterException("订单备注长度不能超过 1000 个字符");
        }
        return trimmed;
    }

    public Long id() {
        return id;
    }

    public long persistedId() {
        if (id == null) {
            throw new IllegalStateException("订单尚未持久化，无持久化 ID");
        }
        return id;
    }

    public String orderNo() {
        return orderNo;
    }

    public String title() {
        return title;
    }

    public long customerId() {
        return customerId;
    }

    public Long opportunityId() {
        return opportunityId;
    }

    public Long quotationId() {
        return quotationId;
    }

    public Long contactId() {
        return contactId;
    }

    public OrderTermsAndPricing termsAndPricing() {
        return termsAndPricing;
    }

    public String currency() {
        return termsAndPricing.currency();
    }

    public BigDecimal exchangeRate() {
        return termsAndPricing.exchangeRate();
    }

    public OrderIncoterm incoterm() {
        return termsAndPricing.incoterm();
    }

    public String paymentTerms() {
        return termsAndPricing.paymentTerms();
    }

    public LocalDate orderDate() {
        return termsAndPricing.orderDate();
    }

    public LocalDate deliveryDate() {
        return termsAndPricing.deliveryDate();
    }

    public BigDecimal discountPercent() {
        return termsAndPricing.discountPercent();
    }

    public BigDecimal freightAmount() {
        return termsAndPricing.freightAmount();
    }

    public BigDecimal insuranceAmount() {
        return termsAndPricing.insuranceAmount();
    }

    public BigDecimal itemsTotalAmount() {
        return termsAndPricing.itemsTotalAmount();
    }

    public BigDecimal totalAmount() {
        return termsAndPricing.totalAmount();
    }

    public OrderApprovalStatus approvalStatus() {
        return approvalStatus;
    }

    public OrderFulfillmentStatus fulfillmentStatus() {
        return fulfillmentStatus;
    }

    public boolean locked() {
        return locked;
    }

    public String rejectReason() {
        return rejectReason;
    }

    public String cancelReason() {
        return cancelReason;
    }

    public Long approverUserId() {
        return approverUserId;
    }

    public Instant approveTime() {
        return approveTime;
    }

    public Instant confirmTime() {
        return confirmTime;
    }

    public Instant completeTime() {
        return completeTime;
    }

    public Instant cancelTime() {
        return cancelTime;
    }

    public OrderOwnership ownership() {
        return ownership;
    }

    public long ownerUserId() {
        return ownership.ownerUserId();
    }

    public Long deptId() {
        return ownership.deptId();
    }

    public long performanceOwnerUserId() {
        return ownership.performanceOwnerUserId();
    }

    public Long performanceDeptId() {
        return ownership.performanceDeptId();
    }

    public String remark() {
        return remark;
    }

    public Set<Change> changes() {
        return changes.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(changes));
    }
}
