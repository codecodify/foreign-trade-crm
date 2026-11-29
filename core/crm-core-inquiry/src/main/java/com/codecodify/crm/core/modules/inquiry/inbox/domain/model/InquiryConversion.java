package com.codecodify.crm.core.modules.inquiry.inbox.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Instant;
import java.util.Objects;

/**
 * 询盘转化关联关系不可变值对象：
 * 内聚转化生成的线索 ID（{@code leadId}）、或关联的已有客户 ID（{@code customerId}）及转化时间（{@code convertTime}）。
 */
public record InquiryConversion(
        Long leadId,
        Long customerId,
        Instant convertTime) {

    public InquiryConversion {
        if (leadId != null && leadId <= 0L) {
            throw new InvalidParameterException("leadId 必须大于 0");
        }
        if (customerId != null && customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if ((leadId != null || customerId != null) && convertTime == null) {
            throw new InvalidParameterException("已转化询盘必须包含 convertTime");
        }
    }

    public static InquiryConversion none() {
        return new InquiryConversion(null, null, null);
    }

    public static InquiryConversion toLead(long leadId, Instant now) {
        Objects.requireNonNull(now, "convertTime 不能为空");
        return new InquiryConversion(leadId, null, now);
    }

    public static InquiryConversion toCustomer(long customerId, Instant now) {
        Objects.requireNonNull(now, "convertTime 不能为空");
        return new InquiryConversion(null, customerId, now);
    }
}
