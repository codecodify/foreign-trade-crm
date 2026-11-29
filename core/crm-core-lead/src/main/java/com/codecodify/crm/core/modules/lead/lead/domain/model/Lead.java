package com.codecodify.crm.core.modules.lead.lead.domain.model;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * 外贸线索（Lead）领域聚合根：
 * 组合 {@link LeadContactProfile} 与 {@link LeadLifecycleState}，
 * 守护线索从建档、写跟进自动推进状态、标记无效与主管恢复、负责人转移到一键转化为客户的生命周期不变量。
 */
public final class Lead {

    public enum Change {
        NAME,
        CONTACT_PROFILE,
        SOURCE,
        PRODUCT_INTENT,
        LIFECYCLE,
        OWNERSHIP,
        REMARK
    }

    private static final int MAX_NAME_LEN = 255;
    private static final int MAX_SOURCE_LEN = 64;
    private static final int MAX_PRODUCT_INTENT_LEN = 500;
    private static final int MAX_REMARK_LEN = 1_000;

    private final Long id;
    private String name;
    private LeadContactProfile contactProfile;
    private String source;
    private String productIntent;
    private LeadLifecycleState lifecycle;
    private long ownerUserId;
    private Long deptId;
    private String remark;
    private final EnumSet<Change> changes = EnumSet.noneOf(Change.class);

    private Lead(
            Long id,
            String name,
            LeadContactProfile contactProfile,
            String source,
            String productIntent,
            LeadLifecycleState lifecycle,
            long ownerUserId,
            Long deptId,
            String remark) {
        this.id = id;
        this.name = normalizeRequiredName(name);
        this.contactProfile = Objects.requireNonNull(contactProfile, "contactProfile 不能为空");
        this.source = normalizeOptional(source, "source", MAX_SOURCE_LEN);
        this.productIntent = normalizeOptional(productIntent, "productIntent", MAX_PRODUCT_INTENT_LEN);
        this.lifecycle = Objects.requireNonNull(lifecycle, "lifecycle 不能为空");
        if (ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        this.ownerUserId = ownerUserId;
        this.deptId = deptId;
        this.remark = normalizeOptional(remark, "remark", MAX_REMARK_LEN);
    }

    /** 创建待持久化的新线索（初始状态为未跟进）。 */
    public static Lead create(
            String name,
            LeadContactProfile contactProfile,
            String source,
            String productIntent,
            long ownerUserId,
            Long deptId,
            Instant contactNextTime,
            String remark) {
        return new Lead(
                null,
                name,
                contactProfile,
                source,
                productIntent,
                LeadLifecycleState.initial(contactNextTime),
                ownerUserId,
                deptId,
                remark);
    }

    /** 从持久化行恢复已存在的线索聚合。 */
    public static Lead restore(
            long id,
            String name,
            LeadContactProfile contactProfile,
            String source,
            String productIntent,
            LeadLifecycleState lifecycle,
            long ownerUserId,
            Long deptId,
            String remark) {
        if (id <= 0L) {
            throw new InvalidParameterException("线索 ID 必须大于 0");
        }
        return new Lead(
                id,
                name,
                contactProfile,
                source,
                productIntent,
                lifecycle,
                ownerUserId,
                deptId,
                remark);
    }

    /** 局部更新未转化且非无效线索的基础资料。 */
    public void updateProfile(
            FieldChange<String> nameChange,
            FieldChange<String> contactNameChange,
            FieldChange<String> contactTitleChange,
            FieldChange<String> emailChange,
            FieldChange<String> mobileChange,
            FieldChange<String> whatsappChange,
            FieldChange<String> websiteChange,
            FieldChange<String> countryCodeChange,
            FieldChange<String> sourceChange,
            FieldChange<String> productIntentChange,
            FieldChange<Instant> contactNextTimeChange,
            FieldChange<String> remarkChange) {
        lifecycle.status().assertEditable();

        nameChange.ifSupplied(v -> {
            String normalized = normalizeRequiredName(v);
            if (!Objects.equals(this.name, normalized)) {
                this.name = normalized;
                changes.add(Change.NAME);
            }
        });

        boolean contactSupplied = contactNameChange.supplied()
                || contactTitleChange.supplied()
                || emailChange.supplied()
                || mobileChange.supplied()
                || whatsappChange.supplied()
                || websiteChange.supplied()
                || countryCodeChange.supplied();
        if (contactSupplied) {
            LeadContactProfile nextProfile = new LeadContactProfile(
                    contactNameChange.supplied() ? contactNameChange.orElseNull() : contactProfile.contactName(),
                    contactTitleChange.supplied() ? contactTitleChange.orElseNull() : contactProfile.contactTitle(),
                    emailChange.supplied() ? emailChange.orElseNull() : contactProfile.email(),
                    mobileChange.supplied() ? mobileChange.orElseNull() : contactProfile.mobile(),
                    whatsappChange.supplied() ? whatsappChange.orElseNull() : contactProfile.whatsapp(),
                    websiteChange.supplied() ? websiteChange.orElseNull() : contactProfile.website(),
                    countryCodeChange.supplied() ? countryCodeChange.orElseNull() : contactProfile.countryCode());
            if (!Objects.equals(this.contactProfile, nextProfile)) {
                this.contactProfile = nextProfile;
                changes.add(Change.CONTACT_PROFILE);
            }
        }

        sourceChange.ifSupplied(v -> {
            String normalized = normalizeOptional(v, "source", MAX_SOURCE_LEN);
            if (!Objects.equals(this.source, normalized)) {
                this.source = normalized;
                changes.add(Change.SOURCE);
            }
        });

        productIntentChange.ifSupplied(v -> {
            String normalized = normalizeOptional(v, "productIntent", MAX_PRODUCT_INTENT_LEN);
            if (!Objects.equals(this.productIntent, normalized)) {
                this.productIntent = normalized;
                changes.add(Change.PRODUCT_INTENT);
            }
        });

        contactNextTimeChange.ifSupplied(v -> {
            LeadLifecycleState nextLifecycle = lifecycle.withContactNextTime(v);
            if (!Objects.equals(this.lifecycle, nextLifecycle)) {
                this.lifecycle = nextLifecycle;
                changes.add(Change.LIFECYCLE);
            }
        });

        remarkChange.ifSupplied(v -> {
            String normalized = normalizeOptional(v, "remark", MAX_REMARK_LEN);
            if (!Objects.equals(this.remark, normalized)) {
                this.remark = normalized;
                changes.add(Change.REMARK);
            }
        });
    }

    /** 记录线索跟进：自动将未跟进推进为跟进中，并更新最近跟进时间与下次联系时间。 */
    public void recordFollowUp(Instant followUpTime, Instant nextContactTime) {
        LeadLifecycleState nextLifecycle = lifecycle.onFollowUpRecorded(followUpTime, nextContactTime);
        if (!Objects.equals(this.lifecycle, nextLifecycle)) {
            this.lifecycle = nextLifecycle;
            changes.add(Change.LIFECYCLE);
        }
    }

    /** 标记线索为无效（必填无效原因）。 */
    public void markDisqualified(String reason) {
        LeadLifecycleState nextLifecycle = lifecycle.onDisqualified(reason);
        this.lifecycle = nextLifecycle;
        changes.add(Change.LIFECYCLE);
    }

    /** 主管恢复无效线索。 */
    public void reopen() {
        LeadLifecycleState nextLifecycle = lifecycle.onReopened();
        this.lifecycle = nextLifecycle;
        changes.add(Change.LIFECYCLE);
    }

    /** 线索转化为正式私海客户后封存状态。 */
    public void markTransformed(long customerId, Instant transformTime) {
        LeadLifecycleState nextLifecycle = lifecycle.onTransformed(customerId, transformTime);
        this.lifecycle = nextLifecycle;
        changes.add(Change.LIFECYCLE);
    }

    /** 转移未转化线索的负责人与归属部门。 */
    public void transferOwnership(long newOwnerUserId, Long newDeptId) {
        lifecycle.status().assertEditable();
        if (newOwnerUserId <= 0L) {
            throw new InvalidParameterException("newOwnerUserId 必须大于 0");
        }
        if (this.ownerUserId != newOwnerUserId || !Objects.equals(this.deptId, newDeptId)) {
            this.ownerUserId = newOwnerUserId;
            this.deptId = newDeptId;
            changes.add(Change.OWNERSHIP);
        }
    }

    private static String normalizeRequiredName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("线索名称不能为空");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_NAME_LEN) {
            throw new InvalidParameterException("线索名称长度不能超过 " + MAX_NAME_LEN + " 个字符");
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
            throw new IllegalStateException("线索尚未持久化，无持久化 ID");
        }
        return id;
    }

    public String name() {
        return name;
    }

    public LeadContactProfile contactProfile() {
        return contactProfile;
    }

    public String contactName() {
        return contactProfile.contactName();
    }

    public String contactTitle() {
        return contactProfile.contactTitle();
    }

    public String email() {
        return contactProfile.email();
    }

    public String mobile() {
        return contactProfile.mobile();
    }

    public String whatsapp() {
        return contactProfile.whatsapp();
    }

    public String website() {
        return contactProfile.website();
    }

    public String countryCode() {
        return contactProfile.countryCode();
    }

    public String source() {
        return source;
    }

    public String productIntent() {
        return productIntent;
    }

    public LeadLifecycleState lifecycle() {
        return lifecycle;
    }

    public LeadStatus status() {
        return lifecycle.status();
    }

    public String disqualifyReason() {
        return lifecycle.disqualifyReason();
    }

    public Long customerId() {
        return lifecycle.customerId();
    }

    public Instant transformTime() {
        return lifecycle.transformTime();
    }

    public Instant contactLastTime() {
        return lifecycle.contactLastTime();
    }

    public Instant contactNextTime() {
        return lifecycle.contactNextTime();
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
