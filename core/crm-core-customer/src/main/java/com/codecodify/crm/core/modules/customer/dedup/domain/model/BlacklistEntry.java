package com.codecodify.crm.core.modules.customer.dedup.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * 客户建档黑名单条目领域聚合根。
 */
public final class BlacklistEntry {

    public enum Change {
        STATUS
    }

    private static final int MAX_REASON_LENGTH = 255;

    private final Long id;
    private final BlacklistMatchType matchType;
    private final String matchValue;
    private final String normalizedValue;
    private final String reason;
    private BlacklistStatus status;
    private final EnumSet<Change> changes = EnumSet.noneOf(Change.class);

    private BlacklistEntry(
            Long id,
            BlacklistMatchType matchType,
            String matchValue,
            String normalizedValue,
            String reason,
            BlacklistStatus status) {
        this.id = id;
        this.matchType = Objects.requireNonNull(matchType, "matchType 不能为空");
        this.matchValue = Objects.requireNonNull(matchValue, "matchValue 不能为空");
        this.normalizedValue = Objects.requireNonNull(normalizedValue, "normalizedValue 不能为空");
        this.reason = reason;
        this.status = Objects.requireNonNull(status, "status 不能为空");
    }

    /** 构造新建的黑名单条目，自动按 matchType 完成规范化与公共邮箱域名禁入校验。 */
    public static BlacklistEntry create(
            BlacklistMatchType matchType,
            String matchValue,
            String reason,
            BlacklistStatus status) {
        if (matchType == null) {
            throw new InvalidParameterException("matchType 不能为空");
        }
        String normalized = matchType.normalizeAndValidate(matchValue);
        String trimmedRaw = matchValue.trim();
        String validReason = normalizeOptionalReason(reason);
        BlacklistStatus resolvedStatus = status == null ? BlacklistStatus.ENABLED : status;
        return new BlacklistEntry(null, matchType, trimmedRaw, normalized, validReason, resolvedStatus);
    }

    /** 从持久化行恢复黑名单聚合根。 */
    public static BlacklistEntry restore(
            long id,
            BlacklistMatchType matchType,
            String matchValue,
            String normalizedValue,
            String reason,
            BlacklistStatus status) {
        if (id <= 0) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        return new BlacklistEntry(id, matchType, matchValue, normalizedValue, reason, status);
    }

    /** 切换启用或停用状态并登记变更。 */
    public void changeStatus(BlacklistStatus newStatus) {
        if (newStatus == null) {
            throw new InvalidParameterException("status 不能为空");
        }
        if (this.status != newStatus) {
            this.status = newStatus;
            this.changes.add(Change.STATUS);
        }
    }

    public Long id() {
        return id;
    }

    public long persistedId() {
        if (id == null) {
            throw new IllegalStateException("未持久化黑名单条目尚未分配 ID");
        }
        return id;
    }

    public BlacklistMatchType matchType() {
        return matchType;
    }

    public String matchValue() {
        return matchValue;
    }

    public String normalizedValue() {
        return normalizedValue;
    }

    public String reason() {
        return reason;
    }

    public BlacklistStatus status() {
        return status;
    }

    public Set<Change> changes() {
        return changes.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(changes));
    }

    private static String normalizeOptionalReason(String rawReason) {
        if (rawReason == null) {
            return null;
        }
        String trimmed = rawReason.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > MAX_REASON_LENGTH) {
            throw new InvalidParameterException("reason 长度不能超过 " + MAX_REASON_LENGTH);
        }
        return trimmed;
    }
}
