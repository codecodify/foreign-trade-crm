package com.codecodify.crm.core.modules.activity;

import com.codecodify.crm.core.common.error.ErrorCode;

/**
 * Activity（跟进记录、待办任务与提醒中心）模块错误码，统一使用 1004xxxxxx 段：
 * 1004000xxx 为模块通用并发冲突，1004001xxx 为跟进记录，1004002xxx 为待办任务，1004003xxx 为提醒中心。
 */
public enum ActivityErrorCodes implements ErrorCode {

    // 1004000xxx 通用并发
    ACTIVITY_CONCURRENT_MODIFICATION(1_004_000_001, "跟进或任务数据并发修改冲突，请重试"),

    // 1004001xxx 跟进记录
    FOLLOW_UP_NOT_FOUND(1_004_001_001, "跟进记录不存在"),
    FOLLOW_UP_BIZ_TARGET_NOT_FOUND(1_004_001_002, "跟进关联的客户或业务单据不存在"),
    FOLLOW_UP_CUSTOMER_IN_POOL_READ_ONLY(1_004_001_003, "公海客户不能直接添加跟进记录，请先领取客户"),
    FOLLOW_UP_MODIFY_FORBIDDEN(1_004_001_004, "仅跟进记录创建人或上级主管可修改或删除该跟进记录"),
    FOLLOW_UP_NEXT_TIME_INVALID(1_004_001_005, "下次联系时间必须晚于本次跟进时间"),
    FOLLOW_UP_MIGRATE_TARGET_INVALID(1_004_001_006, "跟进记录迁移的源对象与目标对象不能相同"),

    // 1004002xxx 待办任务
    TASK_NOT_FOUND(1_004_002_001, "待办任务不存在"),
    TASK_ALREADY_COMPLETED(1_004_002_002, "待办任务已完成，无法执行该操作"),
    TASK_ALREADY_CANCELLED(1_004_002_003, "待办任务已取消，无法执行该操作"),
    TASK_ASSIGNEE_INVALID(1_004_002_004, "任务执行人不存在、已停用或未分配启用部门"),
    TASK_DUE_TIME_INVALID(1_004_002_005, "任务截止时间不能为空"),
    TASK_OWNER_ONLY_OPERATION(1_004_002_006, "仅任务执行人或上级主管可修改或删除该待办任务"),

    // 1004003xxx 提醒中心
    REMINDER_TYPE_INVALID(1_004_003_001, "不支持的提醒类型");

    private final int code;
    private final String message;

    ActivityErrorCodes(int code, String message) {
        this.code = code;
        this.message = message;
    }

    @Override
    public int code() {
        return code;
    }

    @Override
    public String message() {
        return message;
    }
}
