package com.codecodify.crm.core.modules.activity.task.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 待办任务列表视图场景枚举：
 * ALL（权限范围内全部）、OWNED_BY_ME（我负责的）、SUBORDINATE（下属负责的）、TODAY（今日待办）、OVERDUE（已逾期）。
 */
public enum ActivityTaskSceneType {

    ALL,
    OWNED_BY_ME,
    SUBORDINATE,
    TODAY,
    OVERDUE;

    public static ActivityTaskSceneType fromCodeOrDefault(String raw) {
        if (raw == null || raw.isBlank()) {
            return ALL;
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "ALL" -> ALL;
            case "OWNED_BY_ME" -> OWNED_BY_ME;
            case "SUBORDINATE" -> SUBORDINATE;
            case "TODAY" -> TODAY;
            case "OVERDUE" -> OVERDUE;
            default -> throw new InvalidParameterException("未知的任务视图场景：" + raw);
        };
    }
}
