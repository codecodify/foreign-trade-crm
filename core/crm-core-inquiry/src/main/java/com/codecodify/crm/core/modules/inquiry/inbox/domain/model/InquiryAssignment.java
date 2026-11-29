package com.codecodify.crm.core.modules.inquiry.inbox.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * 询盘负责人分配与 24 小时首次回复 SLA 不可变值对象：
 * 内聚负责人、归属部门、命中分配规则、分配时间、首次回复 SLA 截止时间（{@code assignTime + 24h}）与首次回复时间。
 */
public record InquiryAssignment(
        Long ownerUserId,
        Long deptId,
        String assignRule,
        Instant assignTime,
        Instant slaDeadlineTime,
        Instant firstReplyAt) {

    public static final Duration DEFAULT_SLA_DURATION = Duration.ofHours(24);

    public InquiryAssignment {
        if (ownerUserId != null && ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        assignRule = (assignRule == null || assignRule.isBlank()) ? null : assignRule.trim();
    }

    /** 未分配负责人（处于待分配抢单池或疑似垃圾已分级状态）。 */
    public static InquiryAssignment unassigned() {
        return new InquiryAssignment(null, null, null, null, null, null);
    }

    /** 分配给指定负责人并开启 24 小时首次回复 SLA 计时。 */
    public static InquiryAssignment assigned(
            long ownerUserId,
            Long deptId,
            String assignRule,
            Instant assignTime) {
        Objects.requireNonNull(assignTime, "assignTime 不能为空");
        return new InquiryAssignment(
                ownerUserId,
                deptId,
                assignRule,
                assignTime,
                assignTime.plus(DEFAULT_SLA_DURATION),
                null);
    }

    /** 主管重新分配负责人（若尚未回复则重置 24h SLA 截止时间；若已回复则保留原首次回复时间）。 */
    public InquiryAssignment reassigned(
            long newOwnerUserId,
            Long newDeptId,
            String rule,
            Instant now) {
        Objects.requireNonNull(now, "assignTime 不能为空");
        Instant deadline = firstReplyAt != null ? slaDeadlineTime : now.plus(DEFAULT_SLA_DURATION);
        return new InquiryAssignment(
                newOwnerUserId,
                newDeptId,
                rule,
                now,
                deadline,
                firstReplyAt);
    }

    /** 登记首次发出回复的时刻。 */
    public InquiryAssignment withFirstReply(Instant replyTime) {
        Objects.requireNonNull(replyTime, "firstReplyAt 不能为空");
        return new InquiryAssignment(
                ownerUserId,
                deptId,
                assignRule,
                assignTime,
                slaDeadlineTime,
                replyTime);
    }
}
