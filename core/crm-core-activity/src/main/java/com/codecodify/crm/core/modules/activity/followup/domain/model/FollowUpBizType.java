package com.codecodify.crm.core.modules.activity.followup.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 跟进记录挂载的目标业务对象类型枚举。
 */
public enum FollowUpBizType {

    CUSTOMER("customer"),
    LEAD("lead"),
    OPPORTUNITY("opportunity");

    private final String code;

    FollowUpBizType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static FollowUpBizType fromCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("bizType 不能为空");
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "customer" -> CUSTOMER;
            case "lead" -> LEAD;
            case "opportunity" -> OPPORTUNITY;
            default -> throw new InvalidParameterException("不支持的跟进业务类型：" + raw);
        };
    }

    public static FollowUpBizType fromCodeOrDefault(String raw) {
        return (raw == null || raw.isBlank()) ? CUSTOMER : fromCode(raw);
    }
}
