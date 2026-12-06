package com.codecodify.crm.core.modules.lead.lead.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.lead.LeadErrorCodes;

import java.time.Instant;
import java.util.Objects;

/**
 * 线索生命周期联动状态不可变值对象：
 * 封装线索状态（{@link LeadStatus}）、无效原因（{@code disqualifyReason}）、
 * 转化后客户 ID 与转化时间（{@code customerId} / {@code transformTime}），
 * 以及最近跟进时间与下次联系时间（{@code contactLastTime} / {@code contactNextTime}）之间的关联约束。
 */
public record LeadLifecycleState(
        LeadStatus status,
        String disqualifyReason,
        Long customerId,
        Instant transformTime,
        Instant contactLastTime,
        Instant contactNextTime) {

    private static final int MAX_DISQUALIFY_REASON_LEN = 255;

    public LeadLifecycleState {
        Objects.requireNonNull(status, "status 不能为空");
        disqualifyReason = normalizeDisqualifyReason(disqualifyReason);
        if (status == LeadStatus.INVALID && disqualifyReason == null) {
            throw new BusinessException(LeadErrorCodes.LEAD_DISQUALIFY_REASON_REQUIRED);
        }
        if (status == LeadStatus.TRANSFORMED && (customerId == null || customerId <= 0L || transformTime == null)) {
            throw new InvalidParameterException("已转化线索必须包含有效的 customerId 与 transformTime");
        }
    }

    /** 新建线索时的初始生命周期状态（未跟进）。 */
    public static LeadLifecycleState initial(Instant contactNextTime) {
        return new LeadLifecycleState(LeadStatus.UNFOLLOWED, null, null, null, null, contactNextTime);
    }

    /** 记录跟进后的状态流转（未跟进 -> 跟进中，更新最近跟进时间与下次联系时间）。 */
    public LeadLifecycleState onFollowUpRecorded(Instant followUpTime, Instant nextContactTime) {
        Objects.requireNonNull(followUpTime, "followUpTime 不能为空");
        LeadStatus nextStatus = status.statusAfterFollowUp();
        Instant updatedLastTime = (contactLastTime == null || followUpTime.isAfter(contactLastTime))
                ? followUpTime
                : contactLastTime;
        Instant updatedNextTime = nextContactTime != null ? nextContactTime : contactNextTime;
        return new LeadLifecycleState(
                nextStatus,
                null,
                customerId,
                transformTime,
                updatedLastTime,
                updatedNextTime);
    }

    /** 标记线索为无效。 */
    public LeadLifecycleState onDisqualified(String reason) {
        status.assertDisqualifiable();
        String normalized = normalizeDisqualifyReason(reason);
        if (normalized == null) {
            throw new BusinessException(LeadErrorCodes.LEAD_DISQUALIFY_REASON_REQUIRED);
        }
        return new LeadLifecycleState(
                LeadStatus.INVALID,
                normalized,
                null,
                null,
                contactLastTime,
                contactNextTime);
    }

    /** 主管恢复无效线索（根据是否已有跟进记录恢复为跟进中或未跟进）。 */
    public LeadLifecycleState onReopened() {
        LeadStatus reopenedStatus = status.statusAfterReopen(contactLastTime);
        return new LeadLifecycleState(
                reopenedStatus,
                null,
                null,
                null,
                contactLastTime,
                contactNextTime);
    }

    /** 线索一键转化为客户后的状态锁定。 */
    public LeadLifecycleState onTransformed(long targetCustomerId, Instant now) {
        status.assertTransformable();
        if (targetCustomerId <= 0L) {
            throw new InvalidParameterException("targetCustomerId 必须大于 0");
        }
        Objects.requireNonNull(now, "transformTime 不能为空");
        return new LeadLifecycleState(
                LeadStatus.TRANSFORMED,
                null,
                targetCustomerId,
                now,
                contactLastTime,
                contactNextTime);
    }

    public LeadLifecycleState withContactNextTime(Instant nextTime) {
        return new LeadLifecycleState(
                status,
                disqualifyReason,
                customerId,
                transformTime,
                contactLastTime,
                nextTime);
    }

    private static String normalizeDisqualifyReason(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > MAX_DISQUALIFY_REASON_LEN) {
            throw new InvalidParameterException("disqualifyReason 长度不能超过 " + MAX_DISQUALIFY_REASON_LEN + " 个字符");
        }
        return trimmed;
    }
}
