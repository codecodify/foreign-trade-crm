package com.codecodify.crm.core.modules.activity.api.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 统一提醒中心支持的提醒类型枚举（对齐业务规则手册 §3.12）。
 */
public enum ReminderType {

    /** 今日到期未完成待办任务。 */
    TODAY_TASK("今日待办任务"),

    /** 已逾期未完成待办任务。 */
    OVERDUE_TASK("逾期未完成任务"),

    /** 下次联系时间为今日的私海客户。 */
    TODAY_CONTACT_CUSTOMER("今日待跟进客户"),

    /** 已分配但从未产生跟进记录的私海客户。 */
    NEVER_FOLLOWED_CUSTOMER("从未跟进客户"),

    /** 距离自动回收进公海截止时间不足预警天数的私海客户。 */
    POOL_EXPIRING_CUSTOMER("即将进公海预警客户"),

    /** 预留 M2：高意向询盘首次回复 SLA 即将超时或已超时提醒。 */
    INQUIRY_SLA_WARNING("询盘首响 SLA 提醒"),

    /** 预留 M2：商机阶段停留超期停滞提醒。 */
    OPPORTUNITY_STAGNANT("商机停滞提醒"),

    /** 预留 M2：报价单有效期即将届满提醒。 */
    QUOTATION_EXPIRING("报价单到期提醒"),

    /** 预留 M3：回款计划到期提醒。 */
    RECEIPT_PLAN_DUE("回款计划到期提醒");

    private final String label;

    ReminderType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static ReminderType fromCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("提醒类型不能为空");
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "TODAY_TASK" -> TODAY_TASK;
            case "OVERDUE_TASK" -> OVERDUE_TASK;
            case "TODAY_CONTACT_CUSTOMER" -> TODAY_CONTACT_CUSTOMER;
            case "NEVER_FOLLOWED_CUSTOMER" -> NEVER_FOLLOWED_CUSTOMER;
            case "POOL_EXPIRING_CUSTOMER" -> POOL_EXPIRING_CUSTOMER;
            case "INQUIRY_SLA_WARNING" -> INQUIRY_SLA_WARNING;
            case "OPPORTUNITY_STAGNANT" -> OPPORTUNITY_STAGNANT;
            case "QUOTATION_EXPIRING" -> QUOTATION_EXPIRING;
            case "RECEIPT_PLAN_DUE" -> RECEIPT_PLAN_DUE;
            default -> throw new InvalidParameterException("未知的提醒类型：" + raw);
        };
    }
}
