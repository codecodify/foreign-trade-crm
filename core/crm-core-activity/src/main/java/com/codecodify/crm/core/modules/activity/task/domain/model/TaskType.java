package com.codecodify.crm.core.modules.activity.task.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 销售待办任务类型枚举：
 * FOLLOW_UP（客户跟进）、QUOTE（报价准备）、SAMPLE（样品寄送）、PAYMENT（催收款项）、OTHER（其他）。
 */
public enum TaskType {

    FOLLOW_UP,
    QUOTE,
    SAMPLE,
    PAYMENT,
    OTHER;

    public static TaskType fromCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("taskType 不能为空");
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "FOLLOW_UP" -> FOLLOW_UP;
            case "QUOTE" -> QUOTE;
            case "SAMPLE" -> SAMPLE;
            case "PAYMENT" -> PAYMENT;
            case "OTHER" -> OTHER;
            default -> throw new InvalidParameterException("不支持的待办任务类型：" + raw);
        };
    }

    public static TaskType fromCodeOrDefault(String raw) {
        return (raw == null || raw.isBlank()) ? FOLLOW_UP : fromCode(raw);
    }
}
