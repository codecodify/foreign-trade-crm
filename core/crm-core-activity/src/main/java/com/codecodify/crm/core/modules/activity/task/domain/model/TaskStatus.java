package com.codecodify.crm.core.modules.activity.task.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.activity.ActivityErrorCodes;

/**
 * 待办任务状态枚举（Tell, Don't Ask）：
 * 0 待处理（PENDING）、1 已完成（COMPLETED）、2 已取消（CANCELLED）。
 * 集中封装状态流转与可编辑性校验。
 */
public enum TaskStatus {

    PENDING(0),
    COMPLETED(1),
    CANCELLED(2);

    private final int code;

    TaskStatus(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    /** 校验当前状态是否允许流转为已完成。 */
    public void assertCanComplete() {
        switch (this) {
            case PENDING -> {
                // 允许完成
            }
            case COMPLETED -> throw new BusinessException(ActivityErrorCodes.TASK_ALREADY_COMPLETED);
            case CANCELLED -> throw new BusinessException(ActivityErrorCodes.TASK_ALREADY_CANCELLED);
        }
    }

    /** 校验当前状态是否允许流转为已取消。 */
    public void assertCanCancel() {
        switch (this) {
            case PENDING -> {
                // 允许取消
            }
            case COMPLETED -> throw new BusinessException(ActivityErrorCodes.TASK_ALREADY_COMPLETED);
            case CANCELLED -> throw new BusinessException(ActivityErrorCodes.TASK_ALREADY_CANCELLED);
        }
    }

    /** 校验当前状态是否允许编辑任务内容与截止时间。 */
    public void assertEditable() {
        switch (this) {
            case PENDING -> {
                // 允许编辑
            }
            case COMPLETED -> throw new BusinessException(ActivityErrorCodes.TASK_ALREADY_COMPLETED);
            case CANCELLED -> throw new BusinessException(ActivityErrorCodes.TASK_ALREADY_CANCELLED);
        }
    }

    public static TaskStatus fromCode(int code) {
        return switch (code) {
            case 0 -> PENDING;
            case 1 -> COMPLETED;
            case 2 -> CANCELLED;
            default -> throw new InvalidParameterException("未知的任务状态：" + code);
        };
    }
}
