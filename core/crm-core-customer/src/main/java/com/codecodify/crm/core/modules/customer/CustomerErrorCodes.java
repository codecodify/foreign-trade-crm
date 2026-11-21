package com.codecodify.crm.core.modules.customer;

import com.codecodify.crm.core.common.error.ErrorCode;

/**
 * Customer 模块业务错误码，统一使用 1003xxxxxx 段。
 */
public enum CustomerErrorCodes implements ErrorCode {

    // 1003000xxx 通用并发冲突
    CUSTOMER_CONCURRENT_MODIFICATION(1_003_000_001, "客户数据并发修改冲突，请重试"),

    // 1003001xxx 客户与联系人
    CUSTOMER_NOT_FOUND(1_003_001_001, "客户不存在"),
    CUSTOMER_HAS_CONTACTS(1_003_001_002, "客户名下存在联系人，无法删除"),
    CUSTOMER_DEAL_DELETE_FORBIDDEN(1_003_001_003, "已成交客户不允许删除"),
    CUSTOMER_LOCKED_CANNOT_DELETE(1_003_001_004, "已锁定客户不允许删除"),
    CUSTOMER_IN_POOL_READ_ONLY(1_003_001_005, "公海客户不允许直接编辑，请先领取"),
    CONTACT_NOT_FOUND(1_003_001_006, "联系人不存在"),
    CONTACT_MASKED_VALUE_REJECTED(1_003_001_007, "联系方式不能包含脱敏星号（*）"),
    CONTACT_CUSTOMER_MISMATCH(1_003_001_008, "联系人不属于指定客户"),
    CUSTOMER_REFERENCED_BY_BIZ(1_003_001_009, "客户存在关联业务单据，无法删除"),

    // 1003003xxx 公海与负责人校验
    CUSTOMER_TARGET_OWNER_INVALID(1_003_003_011, "目标负责人不存在、已停用或未分配启用部门");

    private final int code;
    private final String message;

    CustomerErrorCodes(int code, String message) {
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
