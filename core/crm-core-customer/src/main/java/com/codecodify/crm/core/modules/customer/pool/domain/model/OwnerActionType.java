package com.codecodify.crm.core.modules.customer.pool.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 客户负责人归属变更动作类型枚举：
 * 1 建档（CREATE）、2 公海领取（CLAIM）、3 手动退回公海（PUT_BACK）、
 * 4 自动回收（AUTO_RECYCLE）、5 主管分配（ASSIGN）、6 客户转移（TRANSFER）、7 客户合并（MERGE）。
 */
public enum OwnerActionType {

    CREATE(1),
    CLAIM(2),
    PUT_BACK(3),
    AUTO_RECYCLE(4),
    ASSIGN(5),
    TRANSFER(6),
    MERGE(7);

    private final int code;

    OwnerActionType(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static OwnerActionType fromCode(int code) {
        return switch (code) {
            case 1 -> CREATE;
            case 2 -> CLAIM;
            case 3 -> PUT_BACK;
            case 4 -> AUTO_RECYCLE;
            case 5 -> ASSIGN;
            case 6 -> TRANSFER;
            case 7 -> MERGE;
            default -> throw new InvalidParameterException("未知的归属变更动作类型：" + code);
        };
    }
}
