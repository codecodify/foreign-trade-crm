package com.codecodify.crm.core.modules.customer.profile.domain.model;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * 客户公司档案领域聚合根，纯 Java 实现并通过 {@link Change} 记录当次变更字段。
 * 归属与公海状态由内聚值对象 {@link CustomerOwnership} 统一维护。
 */
public final class Customer {

    public enum Change {
        NAME,
        WEBSITE,
        COUNTRY_CODE,
        LEVEL,
        STAGE,
        SOURCE,
        TAGS,
        OWNER,
        POOL_STATE,
        DEAL_STATUS,
        LOCK_STATUS,
        CONTACT_TIME,
        REMARK
    }

    private static final int MAX_NAME_LENGTH = 128;
    private static final int MAX_WEBSITE_LENGTH = 255;
    private static final int MAX_COUNTRY_CODE_LENGTH = 16;
    private static final int MAX_SOURCE_LENGTH = 64;
    private static final int MAX_TAGS_LENGTH = 500;
    private static final int MAX_REMARK_LENGTH = 1000;

    private final Long id;
    private String name;
    private String normalizedName;
    private String website;
    private String domain;
    private String countryCode;
    private CustomerLevel level;
    private CustomerStage stage;
    private String source;
    private String tags;
    private CustomerOwnership ownership;
    private boolean dealStatus;
    private boolean lockStatus;
    private Instant contactLastTime;
    private Instant contactNextTime;
    private String remark;
    private Instant createTime;
    private final EnumSet<Change> changes = EnumSet.noneOf(Change.class);

    private Customer(
            Long id,
            String name,
            String normalizedName,
            String website,
            String domain,
            String countryCode,
            CustomerLevel level,
            CustomerStage stage,
            String source,
            String tags,
            CustomerOwnership ownership,
            boolean dealStatus,
            boolean lockStatus,
            Instant contactLastTime,
            Instant contactNextTime,
            String remark) {
        this.id = id;
        this.name = name;
        this.normalizedName = normalizedName;
        this.website = website;
        this.domain = domain;
        this.countryCode = countryCode;
        this.level = level;
        this.stage = stage;
        this.source = source;
        this.tags = tags;
        this.ownership = Objects.requireNonNull(ownership, "ownership 不能为空");
        this.dealStatus = dealStatus;
        this.lockStatus = lockStatus;
        this.contactLastTime = truncateMillis(contactLastTime);
        this.contactNextTime = truncateMillis(contactNextTime);
        this.remark = remark;
    }

    /** 构造新建的私海客户聚合。 */
    public static Customer createPrivate(
            String name,
            String website,
            String countryCode,
            CustomerLevel level,
            CustomerStage stage,
            String source,
            String tags,
            long ownerUserId,
            Long deptId,
            Instant ownerTime,
            Instant contactNextTime,
            String remark) {
        CustomerOwnership initialOwnership = CustomerOwnership.newPrivate(ownerUserId, deptId, ownerTime);
        String validName = requireValidName(name);
        String normName = requireNormalizedName(validName);
        String validWebsite = normalizeOptionalText(website, MAX_WEBSITE_LENGTH, "website");
        String extractedDomain = CustomerNormalizer.extractDomain(validWebsite);
        String validCountry = normalizeOptionalText(countryCode, MAX_COUNTRY_CODE_LENGTH, "countryCode");
        CustomerLevel resolvedLevel = level == null ? CustomerLevel.C : level;
        CustomerStage resolvedStage = stage == null ? CustomerStage.POTENTIAL : stage;
        String validSource = normalizeOptionalText(source, MAX_SOURCE_LENGTH, "source");
        String validTags = normalizeAndValidateTags(tags);
        String validRemark = normalizeOptionalRemark(remark);

        return new Customer(
                null,
                validName,
                normName,
                validWebsite,
                extractedDomain,
                validCountry,
                resolvedLevel,
                resolvedStage,
                validSource,
                validTags,
                initialOwnership,
                false,
                false,
                null,
                contactNextTime,
                validRemark
        );
    }

    /** 从持久化行恢复客户聚合根。 */
    public static Customer restore(
            long id,
            String name,
            String normalizedName,
            String website,
            String domain,
            String countryCode,
            CustomerLevel level,
            CustomerStage stage,
            String source,
            String tags,
            Long ownerUserId,
            Long deptId,
            Instant ownerTime,
            Long preOwnerUserId,
            Instant poolEnteredTime,
            String poolReason,
            long poolGroupId,
            boolean dealStatus,
            boolean lockStatus,
            Instant contactLastTime,
            Instant contactNextTime,
            String remark) {
        if (id <= 0) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        CustomerOwnership restoredOwnership = new CustomerOwnership(
                ownerUserId, deptId, ownerTime, preOwnerUserId, poolEnteredTime, poolReason, poolGroupId);
        return new Customer(
                id,
                name,
                normalizedName,
                website,
                domain,
                countryCode,
                level == null ? CustomerLevel.C : level,
                stage == null ? CustomerStage.POTENTIAL : stage,
                source,
                tags,
                restoredOwnership,
                dealStatus,
                lockStatus,
                contactLastTime,
                contactNextTime,
                remark
        );
    }

    /** 按局部更新字段修改客户资料，名称或网址变化时同步重算规范化名称与域名。 */
    public void updateProfile(
            FieldChange<String> nameChange,
            FieldChange<String> websiteChange,
            FieldChange<String> countryCodeChange,
            FieldChange<String> levelChange,
            FieldChange<String> stageChange,
            FieldChange<String> sourceChange,
            FieldChange<String> tagsChange,
            FieldChange<Instant> contactNextTimeChange,
            FieldChange<String> remarkChange) {
        nameChange.ifSupplied(this::rename);
        websiteChange.ifSupplied(this::changeWebsite);
        countryCodeChange.ifSupplied(this::changeCountryCode);
        levelChange.ifSupplied(v -> changeLevel(CustomerLevel.fromCode(v)));
        stageChange.ifSupplied(v -> changeStage(CustomerStage.fromCode(v)));
        sourceChange.ifSupplied(this::changeSource);
        tagsChange.ifSupplied(this::changeTags);
        contactNextTimeChange.ifSupplied(this::changeContactNextTime);
        remarkChange.ifSupplied(this::changeRemark);
    }

    public void rename(String newName) {
        String validName = requireValidName(newName);
        String normName = requireNormalizedName(validName);
        if (!Objects.equals(this.name, validName) || !Objects.equals(this.normalizedName, normName)) {
            this.name = validName;
            this.normalizedName = normName;
            this.changes.add(Change.NAME);
        }
    }

    public void changeWebsite(String newWebsite) {
        String validWebsite = normalizeOptionalText(newWebsite, MAX_WEBSITE_LENGTH, "website");
        String extractedDomain = CustomerNormalizer.extractDomain(validWebsite);
        if (!Objects.equals(this.website, validWebsite) || !Objects.equals(this.domain, extractedDomain)) {
            this.website = validWebsite;
            this.domain = extractedDomain;
            this.changes.add(Change.WEBSITE);
        }
    }

    public void changeCountryCode(String newCountryCode) {
        String validCountry = normalizeOptionalText(newCountryCode, MAX_COUNTRY_CODE_LENGTH, "countryCode");
        if (!Objects.equals(this.countryCode, validCountry)) {
            this.countryCode = validCountry;
            this.changes.add(Change.COUNTRY_CODE);
        }
    }

    public void changeLevel(CustomerLevel newLevel) {
        if (newLevel == null) {
            throw new InvalidParameterException("level 不能为空");
        }
        if (this.level != newLevel) {
            this.level = newLevel;
            this.changes.add(Change.LEVEL);
        }
    }

    public void changeStage(CustomerStage newStage) {
        if (newStage == null) {
            throw new InvalidParameterException("stage 不能为空");
        }
        if (this.stage != newStage) {
            this.stage = newStage;
            this.changes.add(Change.STAGE);
        }
    }

    public void changeSource(String newSource) {
        String validSource = normalizeOptionalText(newSource, MAX_SOURCE_LENGTH, "source");
        if (!Objects.equals(this.source, validSource)) {
            this.source = validSource;
            this.changes.add(Change.SOURCE);
        }
    }

    public void changeTags(String newTags) {
        String validTags = normalizeAndValidateTags(newTags);
        if (!Objects.equals(this.tags, validTags)) {
            this.tags = validTags;
            this.changes.add(Change.TAGS);
        }
    }

    public void changeContactNextTime(Instant newNextTime) {
        Instant truncated = truncateMillis(newNextTime);
        if (!Objects.equals(this.contactNextTime, truncated)) {
            this.contactNextTime = truncated;
            this.changes.add(Change.CONTACT_TIME);
        }
    }

    public void changeRemark(String newRemark) {
        String validRemark = normalizeOptionalRemark(newRemark);
        if (!Objects.equals(this.remark, validRemark)) {
            this.remark = validRemark;
            this.changes.add(Change.REMARK);
        }
    }

    /** 标记客户已成交；若当前等级低于 B（即 C、D、E），自动提升为 B。 */
    public void markDealt() {
        if (!this.dealStatus) {
            this.dealStatus = true;
            this.changes.add(Change.DEAL_STATUS);
        }
        changeLevel(this.level.upgradeOnFirstDeal());
    }

    /** 记录跟进时刻与可选的下次联系时刻。 */
    public void recordFollowUp(Instant followUpTime, Instant nextContactTime) {
        if (followUpTime == null) {
            throw new InvalidParameterException("followUpTime 不能为空");
        }
        Instant truncatedFollowUp = truncateMillis(followUpTime);
        if (this.contactLastTime == null || truncatedFollowUp.isAfter(this.contactLastTime)) {
            this.contactLastTime = truncatedFollowUp;
            this.changes.add(Change.CONTACT_TIME);
        }
        if (nextContactTime != null) {
            changeContactNextTime(nextContactTime);
        }
    }

    /** 校验客户当前处于私海；若在公海（ownerUserId == null）则拒绝直接修改。 */
    public void assertInPrivatePool() {
        ownership.assertInPrivatePool();
    }

    /** 将私海客户退回或自动回收进公海：已锁定客户禁止退回公海。 */
    public void putBackToPool(String reason, Instant now) {
        if (ownership.isInPool()) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_ALREADY_IN_POOL);
        }
        if (this.lockStatus) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_LOCKED_CANNOT_PUT_POOL);
        }
        this.ownership = this.ownership.putBackToPool(reason, now);
        this.changes.add(Change.OWNER);
        this.changes.add(Change.POOL_STATE);
    }

    /** 锁定私海客户：必须在私海且未成交（已成交客户默认免回收无需锁定）。 */
    public void lock() {
        assertInPrivatePool();
        if (this.dealStatus) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_DEAL_LOCK_NOT_NEEDED);
        }
        if (!this.lockStatus) {
            this.lockStatus = true;
            this.changes.add(Change.LOCK_STATUS);
        }
    }

    /** 解锁私海客户。 */
    public void unlock() {
        assertInPrivatePool();
        if (this.lockStatus) {
            this.lockStatus = false;
            this.changes.add(Change.LOCK_STATUS);
        }
    }

    /** 将私海客户转移给新负责人，同步更新部门、归属时刻并自动解除原负责人的锁定状态。 */
    public void transferTo(long newOwnerId, Long newDeptId, Instant now) {
        this.ownership = this.ownership.transferTo(newOwnerId, newDeptId, now);
        this.changes.add(Change.OWNER);
        this.changes.add(Change.POOL_STATE);
        if (this.lockStatus) {
            this.lockStatus = false;
            this.changes.add(Change.LOCK_STATUS);
        }
    }

    /**
     * 主管客户合并（将 source 合并入当前保留主客户 this）：
     * 校验主从创建时间顺序（必须保留较早创建的记录）与源客户未锁定状态，
     * 自动补齐主客户空白字段、合并标签去重、客户等级取高、合并成交状态与最近跟进时刻。
     */
    public void mergeFrom(Customer source) {
        Objects.requireNonNull(source, "source 不能为空");
        if (Objects.equals(this.persistedId(), source.persistedId())) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_MERGE_SAME_ID);
        }
        this.assertInPrivatePool();
        source.assertInPrivatePool();
        if (source.lockStatus) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_MERGE_SOURCE_LOCKED);
        }
        if (this.createTime != null && source.createTime != null) {
            if (this.createTime.isAfter(source.createTime)
                    || (this.createTime.equals(source.createTime) && this.persistedId() > source.persistedId())) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_MERGE_TARGET_MUST_BE_OLDER);
            }
        } else if (this.persistedId() > source.persistedId()) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_MERGE_TARGET_MUST_BE_OLDER);
        }

        if (this.website == null && source.website != null) {
            changeWebsite(source.website);
        }
        if (this.countryCode == null && source.countryCode != null) {
            changeCountryCode(source.countryCode);
        }
        if (this.source == null && source.source != null) {
            changeSource(source.source);
        }
        if (this.remark == null && source.remark != null) {
            changeRemark(source.remark);
        }
        if (source.tags != null) {
            String combinedTags = this.tags == null ? source.tags : this.tags + "," + source.tags;
            changeTags(combinedTags);
        }
        changeLevel(this.level.higherOf(source.level));
        if (source.dealStatus) {
            markDealt();
        }
        if (source.contactLastTime != null
                && (this.contactLastTime == null || source.contactLastTime.isAfter(this.contactLastTime))) {
            this.contactLastTime = source.contactLastTime;
            this.changes.add(Change.CONTACT_TIME);
        }
    }

    /** 附加持久化记录创建时间（供合并主从先后顺序校验使用）。 */
    public Customer withCreateTime(Instant time) {
        this.createTime = truncateMillis(time);
        return this;
    }

    public Instant createTime() {
        return createTime;
    }

    /** 校验客户是否允许删除：已成交或已锁定客户禁止删除。 */
    public void assertDeletable() {
        if (this.dealStatus) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_DEAL_DELETE_FORBIDDEN);
        }
        if (this.lockStatus) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_LOCKED_CANNOT_DELETE);
        }
    }

    public Long id() {
        return id;
    }

    public long persistedId() {
        if (id == null) {
            throw new IllegalStateException("未持久化客户尚未分配 ID");
        }
        return id;
    }

    public String name() {
        return name;
    }

    public String normalizedName() {
        return normalizedName;
    }

    public String website() {
        return website;
    }

    public String domain() {
        return domain;
    }

    public String countryCode() {
        return countryCode;
    }

    public CustomerLevel level() {
        return level;
    }

    public CustomerStage stage() {
        return stage;
    }

    public String source() {
        return source;
    }

    public String tags() {
        return tags;
    }

    public CustomerOwnership ownership() {
        return ownership;
    }

    public Long ownerUserId() {
        return ownership.ownerUserId();
    }

    public Long deptId() {
        return ownership.deptId();
    }

    public Instant ownerTime() {
        return ownership.ownerTime();
    }

    public Long preOwnerUserId() {
        return ownership.preOwnerUserId();
    }

    public Instant poolEnteredTime() {
        return ownership.poolEnteredTime();
    }

    public String poolReason() {
        return ownership.poolReason();
    }

    public long poolGroupId() {
        return ownership.poolGroupId();
    }

    public boolean dealStatus() {
        return dealStatus;
    }

    public boolean lockStatus() {
        return lockStatus;
    }

    public Instant contactLastTime() {
        return contactLastTime;
    }

    public Instant contactNextTime() {
        return contactNextTime;
    }

    public String remark() {
        return remark;
    }

    public Set<Change> changes() {
        return changes.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(changes));
    }

    private static String requireValidName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            throw new InvalidParameterException("name 不能为空");
        }
        String trimmed = rawName.trim();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new InvalidParameterException("name 长度不能超过 " + MAX_NAME_LENGTH);
        }
        return trimmed;
    }

    private static String requireNormalizedName(String validName) {
        String normalized = CustomerNormalizer.normalizeCompanyName(validName);
        if (normalized == null || normalized.isBlank()) {
            throw new InvalidParameterException("name 规范化后不能为空");
        }
        return normalized;
    }

    private static String normalizeOptionalText(String raw, int maxLen, String field) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLen) {
            throw new InvalidParameterException(field + " 长度不能超过 " + maxLen);
        }
        return trimmed;
    }

    private static String normalizeAndValidateTags(String rawTags) {
        String normalized = CustomerNormalizer.normalizeTags(rawTags);
        if (normalized != null && normalized.length() > MAX_TAGS_LENGTH) {
            throw new InvalidParameterException("tags 长度不能超过 " + MAX_TAGS_LENGTH);
        }
        return normalized;
    }

    private static String normalizeOptionalRemark(String rawRemark) {
        if (rawRemark == null) {
            return null;
        }
        if (rawRemark.length() > MAX_REMARK_LENGTH) {
            throw new InvalidParameterException("remark 长度不能超过 " + MAX_REMARK_LENGTH);
        }
        return rawRemark;
    }

    private static Instant truncateMillis(Instant instant) {
        return instant == null ? null : instant.truncatedTo(ChronoUnit.MILLIS);
    }
}
