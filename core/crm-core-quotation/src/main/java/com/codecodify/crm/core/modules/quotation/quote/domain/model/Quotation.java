package com.codecodify.crm.core.modules.quotation.quote.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.quotation.QuotationErrorCodes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 外贸报价单与形式发票（Quotation / PI）领域聚合根：
 * 组合 {@link QuotationTermsAndPricing} 与 {@link QuotationStatus}，
 * 守护草稿编辑、底价与折扣审批触发、主管审批通过/驳回、撤回重编、发送、客户确认与一键生成形式发票（PI）的状态机不变量。
 */
public final class Quotation {

    public enum Change {
        RELATIONS,
        TERMS_AND_PRICING,
        STATUS_AND_AUDIT,
        PI_CONVERSION,
        REMARK
    }

    private static final int MAX_QUOTE_NO_LEN = 64;
    private static final int MAX_REJECT_REASON_LEN = 255;
    private static final int MAX_REMARK_LEN = 1_000;
    private static final Pattern CODE_PATTERN = Pattern.compile("^[A-Z0-9][A-Z0-9._-]{0,63}$");

    private final Long id;
    private final String quoteNo;
    private final long customerId;
    private Long opportunityId;
    private Long contactId;
    private QuotationTermsAndPricing termsAndPricing;
    private QuotationStatus status;
    private String rejectReason;
    private Long approverUserId;
    private Instant approveTime;
    private Instant sentTime;
    private Instant confirmTime;
    private String piNo;
    private Instant piTime;
    private final long ownerUserId;
    private final Long deptId;
    private String remark;
    private final EnumSet<Change> changes = EnumSet.noneOf(Change.class);

    private Quotation(
            Long id,
            String quoteNo,
            long customerId,
            Long opportunityId,
            Long contactId,
            QuotationTermsAndPricing termsAndPricing,
            QuotationStatus status,
            String rejectReason,
            Long approverUserId,
            Instant approveTime,
            Instant sentTime,
            Instant confirmTime,
            String piNo,
            Instant piTime,
            long ownerUserId,
            Long deptId,
            String remark) {
        this.id = id;
        this.quoteNo = normalizeQuoteNo(quoteNo);
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if (opportunityId != null && opportunityId <= 0L) {
            throw new InvalidParameterException("opportunityId 必须大于 0");
        }
        if (contactId != null && contactId <= 0L) {
            throw new InvalidParameterException("contactId 必须大于 0");
        }
        this.customerId = customerId;
        this.opportunityId = opportunityId;
        this.contactId = contactId;
        this.termsAndPricing = Objects.requireNonNull(termsAndPricing, "termsAndPricing 不能为空");
        this.status = Objects.requireNonNull(status, "status 不能为空");
        this.rejectReason = normalizeOptional(rejectReason, "rejectReason", MAX_REJECT_REASON_LEN);
        this.approverUserId = approverUserId;
        this.approveTime = approveTime;
        this.sentTime = sentTime;
        this.confirmTime = confirmTime;
        this.piNo = piNo == null ? null : normalizeQuoteNo(piNo);
        this.piTime = piTime;
        if (ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        this.ownerUserId = ownerUserId;
        this.deptId = deptId;
        this.remark = normalizeOptional(remark, "remark", MAX_REMARK_LEN);
    }

    /** 创建待持久化的新报价单（初始状态为草稿 DRAFT）。 */
    public static Quotation createDraft(
            String quoteNo,
            long customerId,
            Long opportunityId,
            Long contactId,
            QuotationTermsAndPricing termsAndPricing,
            long ownerUserId,
            Long deptId,
            String remark) {
        return new Quotation(
                null,
                quoteNo,
                customerId,
                opportunityId,
                contactId,
                termsAndPricing,
                QuotationStatus.DRAFT,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                ownerUserId,
                deptId,
                remark);
    }

    /** 从持久化行恢复已存在的报价单聚合。 */
    public static Quotation restore(
            long id,
            String quoteNo,
            long customerId,
            Long opportunityId,
            Long contactId,
            QuotationTermsAndPricing termsAndPricing,
            QuotationStatus status,
            String rejectReason,
            Long approverUserId,
            Instant approveTime,
            Instant sentTime,
            Instant confirmTime,
            String piNo,
            Instant piTime,
            long ownerUserId,
            Long deptId,
            String remark) {
        if (id <= 0L) {
            throw new InvalidParameterException("报价单 ID 必须大于 0");
        }
        return new Quotation(
                id,
                quoteNo,
                customerId,
                opportunityId,
                contactId,
                termsAndPricing,
                status,
                rejectReason,
                approverUserId,
                approveTime,
                sentTime,
                confirmTime,
                piNo,
                piTime,
                ownerUserId,
                deptId,
                remark);
    }

    /**
     * 修改草稿或已驳回报价单的商务条款、计价与备注：
     * 若原状态为已驳回（REJECTED），修改保存后自动重置回草稿（DRAFT）并清空驳回原因。
     */
    public void updateDraftOrRejected(
            Long nextOpportunityId,
            Long nextContactId,
            QuotationTermsAndPricing nextTermsAndPricing,
            String nextRemark) {
        status.assertEditable();
        Objects.requireNonNull(nextTermsAndPricing, "termsAndPricing 不能为空");

        if (!Objects.equals(this.opportunityId, nextOpportunityId)
                || !Objects.equals(this.contactId, nextContactId)) {
            this.opportunityId = nextOpportunityId;
            this.contactId = nextContactId;
            changes.add(Change.RELATIONS);
        }
        if (!Objects.equals(this.termsAndPricing, nextTermsAndPricing)) {
            this.termsAndPricing = nextTermsAndPricing;
            changes.add(Change.TERMS_AND_PRICING);
        }
        String normalizedRemark = normalizeOptional(nextRemark, "remark", MAX_REMARK_LEN);
        if (!Objects.equals(this.remark, normalizedRemark)) {
            this.remark = normalizedRemark;
            changes.add(Change.REMARK);
        }
        if (this.status == QuotationStatus.REJECTED) {
            this.status = QuotationStatus.DRAFT;
            this.rejectReason = null;
            this.approverUserId = null;
            this.approveTime = null;
            changes.add(Change.STATUS_AND_AUDIT);
        }
    }

    /** 提交报价单：若触发底价或折扣红线则进入待审批（1），否则直接免审进入已批准（2）。 */
    public QuotationStatus submit(long operatorUserId, Instant now) {
        QuotationStatus nextStatus = status.statusOnSubmit(termsAndPricing.approvalRequired());
        this.status = nextStatus;
        this.rejectReason = null;
        if (nextStatus == QuotationStatus.APPROVED) {
            this.approverUserId = operatorUserId;
            this.approveTime = now;
        } else {
            this.approverUserId = null;
            this.approveTime = null;
        }
        changes.add(Change.STATUS_AND_AUDIT);
        return nextStatus;
    }

    /** 主管或老板审批通过处于待审批状态的报价单。 */
    public void approve(long approverId, Instant now) {
        status.assertPendingApproval();
        this.status = QuotationStatus.APPROVED;
        this.rejectReason = null;
        this.approverUserId = approverId;
        this.approveTime = now;
        changes.add(Change.STATUS_AND_AUDIT);
    }

    /** 主管或老板驳回处于待审批状态的报价单（必填驳回原因）。 */
    public void reject(long approverId, String reason, Instant now) {
        status.assertPendingApproval();
        String normalizedReason = normalizeOptional(reason, "rejectReason", MAX_REJECT_REASON_LEN);
        if (normalizedReason == null) {
            throw new BusinessException(QuotationErrorCodes.QUOTATION_REJECT_REASON_REQUIRED);
        }
        this.status = QuotationStatus.REJECTED;
        this.rejectReason = normalizedReason;
        this.approverUserId = approverId;
        this.approveTime = now;
        changes.add(Change.STATUS_AND_AUDIT);
    }

    /** 将待审批或已批准（尚未发送/转 PI）的报价单撤回至草稿以便重新调整价格。 */
    public void withdrawToDraft() {
        status.assertWithdrawable();
        this.status = QuotationStatus.DRAFT;
        this.rejectReason = null;
        this.approverUserId = null;
        this.approveTime = null;
        changes.add(Change.STATUS_AND_AUDIT);
    }

    /** 标记已批准的报价单为已发送给客户。 */
    public void markSent(Instant now) {
        status.assertSendable();
        this.status = QuotationStatus.SENT;
        this.sentTime = Objects.requireNonNull(now, "sentTime 不能为空");
        changes.add(Change.STATUS_AND_AUDIT);
    }

    /** 登记客户已确认报价单。 */
    public void markConfirmed(Instant now) {
        status.assertConfirmable();
        this.status = QuotationStatus.CONFIRMED;
        this.confirmTime = Objects.requireNonNull(now, "confirmTime 不能为空");
        changes.add(Change.STATUS_AND_AUDIT);
    }

    /** 一键由报价单生成形式发票（PI），锁定状态为 CONVERTED_PI（6）。 */
    public String convertToPi(String customPiNo, Instant now) {
        status.assertConvertibleToPi();
        Objects.requireNonNull(now, "piTime 不能为空");
        String effectivePiNo = (customPiNo != null && !customPiNo.isBlank())
                ? normalizeQuoteNo(customPiNo)
                : normalizeQuoteNo("PI-" + quoteNo);
        this.piNo = effectivePiNo;
        this.piTime = now;
        this.status = QuotationStatus.CONVERTED_PI;
        if (this.confirmTime == null) {
            this.confirmTime = now;
            changes.add(Change.STATUS_AND_AUDIT);
        }
        changes.add(Change.PI_CONVERSION);
        changes.add(Change.STATUS_AND_AUDIT);
        return effectivePiNo;
    }

    public static String normalizeQuoteNo(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("报价单或 PI 编号不能为空");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (normalized.length() > MAX_QUOTE_NO_LEN || !CODE_PATTERN.matcher(normalized).matches()) {
            throw new InvalidParameterException(
                    "编号长度不能超过 64 个字符，且仅允许大写字母、数字、点、下划线与连字符");
        }
        return normalized;
    }

    private static String normalizeOptional(String raw, String field, int maxLength) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new InvalidParameterException(field + " 长度不能超过 " + maxLength + " 个字符");
        }
        return trimmed;
    }

    public Long id() {
        return id;
    }

    public long persistedId() {
        if (id == null) {
            throw new IllegalStateException("报价单尚未持久化，无持久化 ID");
        }
        return id;
    }

    public String quoteNo() {
        return quoteNo;
    }

    public long customerId() {
        return customerId;
    }

    public Long opportunityId() {
        return opportunityId;
    }

    public Long contactId() {
        return contactId;
    }

    public QuotationTermsAndPricing termsAndPricing() {
        return termsAndPricing;
    }

    public String currency() {
        return termsAndPricing.currency();
    }

    public BigDecimal exchangeRate() {
        return termsAndPricing.exchangeRate();
    }

    public TradeIncoterm incoterm() {
        return termsAndPricing.incoterm();
    }

    public LocalDate validUntil() {
        return termsAndPricing.validUntil();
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

    public boolean approvalRequired() {
        return termsAndPricing.approvalRequired();
    }

    public QuotationStatus status() {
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

    public Instant sentTime() {
        return sentTime;
    }

    public Instant confirmTime() {
        return confirmTime;
    }

    public String piNo() {
        return piNo;
    }

    public Instant piTime() {
        return piTime;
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
