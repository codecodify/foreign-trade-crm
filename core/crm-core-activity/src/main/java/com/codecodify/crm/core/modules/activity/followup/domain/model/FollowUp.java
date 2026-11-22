package com.codecodify.crm.core.modules.activity.followup.domain.model;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.activity.ActivityErrorCodes;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * 销售跟进记录领域聚合根。
 */
public final class FollowUp {

    public static final int MAX_CONTENT_LENGTH = 2_000;

    public enum Change {
        FOLLOW_UP_WAY,
        CONTENT,
        NEXT_CONTACT_TIME,
        CONTACT_ID
    }

    private final Long id;
    private FollowUpTarget target;
    private FollowUpWay followUpWay;
    private String content;
    private final Instant followUpTime;
    private Instant nextContactTime;
    private final long ownerUserId;
    private final Long deptId;
    private final EnumSet<Change> changes = EnumSet.noneOf(Change.class);

    private FollowUp(
            Long id,
            FollowUpTarget target,
            FollowUpWay followUpWay,
            String content,
            Instant followUpTime,
            Instant nextContactTime,
            long ownerUserId,
            Long deptId) {
        this.id = id;
        this.target = Objects.requireNonNull(target, "target 不能为空");
        this.followUpWay = Objects.requireNonNull(followUpWay, "followUpWay 不能为空");
        this.content = requireValidContent(content);
        if (followUpTime == null) {
            throw new InvalidParameterException("followUpTime 不能为空");
        }
        if (ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        this.followUpTime = truncateMillis(followUpTime);
        this.nextContactTime = validateNextContactTime(this.followUpTime, truncateMillis(nextContactTime));
        this.ownerUserId = ownerUserId;
        this.deptId = deptId;
    }

    /** 构造新建的跟进记录。 */
    public static FollowUp create(
            FollowUpTarget target,
            FollowUpWay followUpWay,
            String content,
            Instant followUpTime,
            Instant nextContactTime,
            long ownerUserId,
            Long deptId) {
        return new FollowUp(
                null,
                target,
                followUpWay,
                content,
                followUpTime,
                nextContactTime,
                ownerUserId,
                deptId);
    }

    /** 从持久化行恢复跟进记录聚合根。 */
    public static FollowUp restore(
            long id,
            FollowUpTarget target,
            FollowUpWay followUpWay,
            String content,
            Instant followUpTime,
            Instant nextContactTime,
            long ownerUserId,
            Long deptId) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        return new FollowUp(
                id,
                target,
                followUpWay,
                content,
                followUpTime,
                nextContactTime,
                ownerUserId,
                deptId);
    }

    /** 按 FieldChange 局部更新跟进方式、内容、关联联系人与下次联系时间。 */
    public void update(
            FieldChange<String> wayChange,
            FieldChange<String> contentChange,
            FieldChange<Long> contactIdChange,
            FieldChange<Instant> nextContactTimeChange) {
        wayChange.ifSupplied(rawWay -> {
            FollowUpWay newWay = FollowUpWay.fromCode(rawWay);
            if (this.followUpWay != newWay) {
                this.followUpWay = newWay;
                this.changes.add(Change.FOLLOW_UP_WAY);
            }
        });
        contentChange.ifSupplied(rawContent -> {
            String newContent = requireValidContent(rawContent);
            if (!Objects.equals(this.content, newContent)) {
                this.content = newContent;
                this.changes.add(Change.CONTENT);
            }
        });
        contactIdChange.ifSupplied(newContactId -> {
            if (!Objects.equals(this.target.contactId(), newContactId)) {
                this.target = this.target.withContactId(newContactId);
                this.changes.add(Change.CONTACT_ID);
            }
        });
        nextContactTimeChange.ifSupplied(rawNextTime -> {
            Instant validNextTime = validateNextContactTime(this.followUpTime, truncateMillis(rawNextTime));
            if (!Objects.equals(this.nextContactTime, validNextTime)) {
                this.nextContactTime = validNextTime;
                this.changes.add(Change.NEXT_CONTACT_TIME);
            }
        });
    }

    public Long id() {
        return id;
    }

    public long persistedId() {
        if (id == null) {
            throw new IllegalStateException("未持久化跟进记录尚未分配 ID");
        }
        return id;
    }

    public FollowUpTarget target() {
        return target;
    }

    public FollowUpBizType bizType() {
        return target.bizType();
    }

    public long bizId() {
        return target.bizId();
    }

    public Long customerId() {
        return target.customerId();
    }

    public Long contactId() {
        return target.contactId();
    }

    public FollowUpWay followUpWay() {
        return followUpWay;
    }

    public String content() {
        return content;
    }

    public Instant followUpTime() {
        return followUpTime;
    }

    public Instant nextContactTime() {
        return nextContactTime;
    }

    public long ownerUserId() {
        return ownerUserId;
    }

    public Long deptId() {
        return deptId;
    }

    public Set<Change> changes() {
        return changes.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(changes));
    }

    private static String requireValidContent(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("跟进内容 content 不能为空");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_CONTENT_LENGTH) {
            throw new InvalidParameterException("跟进内容长度不能超过 " + MAX_CONTENT_LENGTH + " 个字符");
        }
        return trimmed;
    }

    private static Instant validateNextContactTime(Instant followUpTime, Instant nextContactTime) {
        if (nextContactTime == null) {
            return null;
        }
        if (!nextContactTime.isAfter(followUpTime)) {
            throw new BusinessException(ActivityErrorCodes.FOLLOW_UP_NEXT_TIME_INVALID);
        }
        return nextContactTime;
    }

    private static Instant truncateMillis(Instant instant) {
        return instant == null ? null : instant.truncatedTo(ChronoUnit.MILLIS);
    }
}
