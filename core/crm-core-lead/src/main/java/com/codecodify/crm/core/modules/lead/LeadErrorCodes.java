package com.codecodify.crm.core.modules.lead;

import com.codecodify.crm.core.common.error.ErrorCode;

/**
 * Lead 模块（{@code 1006xxxxxx}）错误码定义。
 * <ul>
 *     <li>{@code 1006001xxx}：01-线索管理与转化（{@code lead}）</li>
 * </ul>
 */
public enum LeadErrorCodes implements ErrorCode {

    // ==================== 01 线索管理与转化 (1006001xxx) ====================
    LEAD_NOT_FOUND(1_006_001_001, "线索不存在或已删除"),
    LEAD_ALREADY_TRANSFORMED(1_006_001_002, "线索已转化为客户，不可重复转化、修改或删除"),
    LEAD_INVALID_CANNOT_OPERATE(1_006_001_003, "线索已标记为无效，请先恢复后再执行该操作"),
    LEAD_DISQUALIFY_REASON_REQUIRED(1_006_001_004, "标记线索无效时必须填写无效原因"),
    LEAD_NOT_INVALID_CANNOT_REOPEN(1_006_001_005, "仅处于无效状态的线索允许执行恢复操作"),
    LEAD_OWNER_INVALID(1_006_001_006, "指定的线索负责人不存在、已停用或未分配启用部门"),
    LEAD_CONCURRENT_MODIFICATION(1_006_001_007, "线索数据存在并发修改，请刷新后重试"),
    LEAD_REFERENCED_BY_BIZ(1_006_001_008, "线索已被询盘、跟进记录或待办任务引用，无法直接删除");

    private final int code;
    private final String message;

    LeadErrorCodes(int code, String message) {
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
