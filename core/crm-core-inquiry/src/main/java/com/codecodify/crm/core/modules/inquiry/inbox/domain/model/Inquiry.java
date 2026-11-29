package com.codecodify.crm.core.modules.inquiry.inbox.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.inquiry.InquiryErrorCodes;
import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryGrade;

import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * 外贸询盘（Inquiry）领域聚合根：
 * 组合 {@link InquirySenderProfile}、{@link InquiryAssignment} 与 {@link InquiryConversion}，
 * 守护询盘分级、分配、首次回复登记、转线索/关联客户、主管解除关联、标记忽略与恢复的状态机不变量。
 */
public final class Inquiry {

    public enum Change {
        GRADE,
        STATUS,
        ASSIGNMENT,
        CONVERSION,
        IGNORE_REASON
    }

    private static final int MAX_SUBJECT_LEN = 255;
    private static final int MAX_CONTENT_LEN = 4_000;
    private static final int MAX_GRADE_REASON_LEN = 500;
    private static final int MAX_IGNORE_REASON_LEN = 255;

    private final Long id;
    private final InquirySource source;
    private final String subject;
    private final String content;
    private final InquirySenderProfile senderProfile;
    private final Long productId;
    private final Long productCategoryId;
    private final Integer expectedQuantity;
    private InquiryGrade grade;
    private String gradeReason;
    private InquiryStatus status;
    private InquiryAssignment assignment;
    private InquiryConversion conversion;
    private String ignoreReason;
    private final EnumSet<Change> changes = EnumSet.noneOf(Change.class);

    private Inquiry(
            Long id,
            InquirySource source,
            String subject,
            String content,
            InquirySenderProfile senderProfile,
            Long productId,
            Long productCategoryId,
            Integer expectedQuantity,
            InquiryGrade grade,
            String gradeReason,
            InquiryStatus status,
            InquiryAssignment assignment,
            InquiryConversion conversion,
            String ignoreReason) {
        this.id = id;
        this.source = Objects.requireNonNull(source, "source 不能为空");
        this.subject = normalizeRequired(subject, "subject", MAX_SUBJECT_LEN);
        this.content = normalizeRequired(content, "content", MAX_CONTENT_LEN);
        this.senderProfile = Objects.requireNonNull(senderProfile, "senderProfile 不能为空");
        if (productId != null && productId <= 0L) {
            throw new InvalidParameterException("productId 必须大于 0");
        }
        if (productCategoryId != null && productCategoryId <= 0L) {
            throw new InvalidParameterException("productCategoryId 必须大于 0");
        }
        if (expectedQuantity != null && expectedQuantity < 1) {
            throw new InvalidParameterException("expectedQuantity 必须大于等于 1");
        }
        this.productId = productId;
        this.productCategoryId = productCategoryId;
        this.expectedQuantity = expectedQuantity;
        this.grade = Objects.requireNonNull(grade, "grade 不能为空");
        this.gradeReason = normalizeOptional(gradeReason, "gradeReason", MAX_GRADE_REASON_LEN);
        this.status = Objects.requireNonNull(status, "status 不能为空");
        this.assignment = Objects.requireNonNull(assignment, "assignment 不能为空");
        this.conversion = Objects.requireNonNull(conversion, "conversion 不能为空");
        this.ignoreReason = normalizeOptional(ignoreReason, "ignoreReason", MAX_IGNORE_REASON_LEN);
    }

    /** 创建已完成分级与初始分配判定的新询盘。 */
    public static Inquiry create(
            InquirySource source,
            String subject,
            String content,
            InquirySenderProfile senderProfile,
            Long productId,
            Long productCategoryId,
            Integer expectedQuantity,
            InquiryGrade grade,
            String gradeReason,
            InquiryAssignment assignment) {
        InquiryStatus initialStatus;
        if (assignment.ownerUserId() != null) {
            initialStatus = InquiryStatus.ASSIGNED;
        } else if (grade == InquiryGrade.SPAM) {
            initialStatus = InquiryStatus.CLASSIFIED;
        } else {
            initialStatus = InquiryStatus.PENDING_ASSIGN;
        }
        return new Inquiry(
                null,
                source,
                subject,
                content,
                senderProfile,
                productId,
                productCategoryId,
                expectedQuantity,
                grade,
                gradeReason,
                initialStatus,
                assignment,
                InquiryConversion.none(),
                null);
    }

    /** 从持久化行恢复已存在的询盘聚合。 */
    public static Inquiry restore(
            long id,
            InquirySource source,
            String subject,
            String content,
            InquirySenderProfile senderProfile,
            Long productId,
            Long productCategoryId,
            Integer expectedQuantity,
            InquiryGrade grade,
            String gradeReason,
            InquiryStatus status,
            InquiryAssignment assignment,
            InquiryConversion conversion,
            String ignoreReason) {
        if (id <= 0L) {
            throw new InvalidParameterException("询盘 ID 必须大于 0");
        }
        return new Inquiry(
                id,
                source,
                subject,
                content,
                senderProfile,
                productId,
                productCategoryId,
                expectedQuantity,
                grade,
                gradeReason,
                status,
                assignment,
                conversion,
                ignoreReason);
    }

    /** 业务员或主管修改询盘分级建议。 */
    public void reclassify(InquiryGrade newGrade, String reason) {
        Objects.requireNonNull(newGrade, "grade 不能为空");
        status.assertClassifiable();
        String normalizedReason = normalizeOptional(reason, "gradeReason", MAX_GRADE_REASON_LEN);
        if (this.grade != newGrade || !Objects.equals(this.gradeReason, normalizedReason)) {
            this.grade = newGrade;
            this.gradeReason = normalizedReason;
            changes.add(Change.GRADE);
        }
        // 若原先为 SPAM 停留在已分级（1）且无负责人，人工改回有效等级后自动进入待分配池（2）
        if (this.status == InquiryStatus.CLASSIFIED
                && this.assignment.ownerUserId() == null
                && newGrade != InquiryGrade.SPAM) {
            this.status = InquiryStatus.PENDING_ASSIGN;
            changes.add(Change.STATUS);
        }
    }

    /** 主管手动分配或重新分配询盘负责人。 */
    public void assignTo(long targetOwnerUserId, Long targetDeptId, Instant now) {
        status.assertAssignable();
        this.assignment = assignment.reassigned(targetOwnerUserId, targetDeptId, "MANAGER_ASSIGN", now);
        changes.add(Change.ASSIGNMENT);
        if (this.status == InquiryStatus.CLASSIFIED || this.status == InquiryStatus.PENDING_ASSIGN) {
            this.status = InquiryStatus.ASSIGNED;
            changes.add(Change.STATUS);
        }
    }

    /** 业务员登记发出首次回复，记录 first_reply_at 并推进状态至已回复（不可回退）。 */
    public void recordFirstReply(Instant replyTime) {
        status.assertRepliable(assignment.ownerUserId(), assignment.firstReplyAt());
        this.assignment = assignment.withFirstReply(replyTime);
        this.status = InquiryStatus.REPLIED;
        changes.add(Change.ASSIGNMENT);
        changes.add(Change.STATUS);
    }

    /** 一键将询盘转化为线索，锁定状态为已转化（5）。 */
    public void markConvertedToLead(long leadId, Instant now) {
        status.assertConvertible(assignment.ownerUserId());
        this.conversion = InquiryConversion.toLead(leadId, now);
        this.status = InquiryStatus.CONVERTED;
        changes.add(Change.CONVERSION);
        changes.add(Change.STATUS);
    }

    /** 将询盘关联到已有私海客户，锁定状态为已转化（5）。 */
    public void markLinkedToCustomer(long customerId, Instant now) {
        status.assertConvertible(assignment.ownerUserId());
        this.conversion = InquiryConversion.toCustomer(customerId, now);
        this.status = InquiryStatus.CONVERTED;
        changes.add(Change.CONVERSION);
        changes.add(Change.STATUS);
    }

    /** 主管解除误转关联（回退至已回复或已分配状态）。 */
    public void unlinkConversion() {
        InquiryStatus previousStatus = status.statusAfterUnlink(
                assignment.firstReplyAt(), assignment.ownerUserId());
        this.conversion = InquiryConversion.none();
        this.status = previousStatus;
        changes.add(Change.CONVERSION);
        changes.add(Change.STATUS);
    }

    /** 人工确认忽略垃圾或推销询盘。 */
    public void markIgnored(String reason) {
        status.assertIgnorable();
        String normalized = normalizeOptional(reason, "ignoreReason", MAX_IGNORE_REASON_LEN);
        if (normalized == null) {
            throw new BusinessException(InquiryErrorCodes.INQUIRY_IGNORE_REASON_REQUIRED);
        }
        this.ignoreReason = normalized;
        this.status = InquiryStatus.IGNORED;
        changes.add(Change.IGNORE_REASON);
        changes.add(Change.STATUS);
    }

    /** 人工恢复已忽略的询盘。 */
    public void restoreFromIgnored() {
        InquiryStatus restoredStatus = status.statusAfterRestore(
                assignment.ownerUserId(), assignment.firstReplyAt());
        this.ignoreReason = null;
        this.status = restoredStatus;
        changes.add(Change.IGNORE_REASON);
        changes.add(Change.STATUS);
    }

    private static String normalizeRequired(String raw, String field, int maxLength) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException(field + " 不能为空");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLength) {
            throw new InvalidParameterException(field + " 长度不能超过 " + maxLength + " 个字符");
        }
        return trimmed;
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
            throw new IllegalStateException("询盘尚未持久化，无持久化 ID");
        }
        return id;
    }

    public InquirySource source() {
        return source;
    }

    public String subject() {
        return subject;
    }

    public String content() {
        return content;
    }

    public InquirySenderProfile senderProfile() {
        return senderProfile;
    }

    public String companyName() {
        return senderProfile.companyName();
    }

    public String contactName() {
        return senderProfile.contactName();
    }

    public String email() {
        return senderProfile.email();
    }

    public String mobile() {
        return senderProfile.mobile();
    }

    public String whatsapp() {
        return senderProfile.whatsapp();
    }

    public String website() {
        return senderProfile.website();
    }

    public String countryCode() {
        return senderProfile.countryCode();
    }

    public Long productId() {
        return productId;
    }

    public Long productCategoryId() {
        return productCategoryId;
    }

    public Integer expectedQuantity() {
        return expectedQuantity;
    }

    public InquiryGrade grade() {
        return grade;
    }

    public String gradeReason() {
        return gradeReason;
    }

    public InquiryStatus status() {
        return status;
    }

    public InquiryAssignment assignment() {
        return assignment;
    }

    public Long ownerUserId() {
        return assignment.ownerUserId();
    }

    public Long deptId() {
        return assignment.deptId();
    }

    public String assignRule() {
        return assignment.assignRule();
    }

    public Instant assignTime() {
        return assignment.assignTime();
    }

    public Instant slaDeadlineTime() {
        return assignment.slaDeadlineTime();
    }

    public Instant firstReplyAt() {
        return assignment.firstReplyAt();
    }

    public InquiryConversion conversion() {
        return conversion;
    }

    public Long leadId() {
        return conversion.leadId();
    }

    public Long customerId() {
        return conversion.customerId();
    }

    public Instant convertTime() {
        return conversion.convertTime();
    }

    public String ignoreReason() {
        return ignoreReason;
    }

    public Set<Change> changes() {
        return changes.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(changes));
    }
}
