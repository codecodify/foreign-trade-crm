package com.codecodify.crm.core.modules.activity.task.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 待办任务优先级枚举：1 低（LOW）、2 中（MEDIUM）、3 高（HIGH）、4 紧急（URGENT）。
 */
public enum TaskPriority {

    LOW(1),
    MEDIUM(2),
    HIGH(3),
    URGENT(4);

    private final int code;

    TaskPriority(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static TaskPriority fromCode(int code) {
        return switch (code) {
            case 1 -> LOW;
            case 2 -> MEDIUM;
            case 3 -> HIGH;
            case 4 -> URGENT;
            default -> throw new InvalidParameterException("不支持的任务优先级：" + code);
        };
    }

    public static TaskPriority fromCodeOrDefault(Integer code) {
        return code == null ? MEDIUM : fromCode(code);
    }
}
