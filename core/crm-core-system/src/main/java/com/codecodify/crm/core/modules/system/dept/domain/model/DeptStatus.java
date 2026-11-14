package com.codecodify.crm.core.modules.system.dept.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/** 部门状态；禁用仍表示部门存在，不等于逻辑删除。 */
public enum DeptStatus {
    /** 启用。 */
    ENABLED(0),
    /** 禁用。 */
    DISABLED(1);

    /** 持久化编码。 */
    private final int code;

    DeptStatus(int code) {
        this.code = code;
    }

    /** 返回持久化编码。 */
    public int code() {
        return code;
    }

    /** 按编码解析状态，非法编码报错。 */
    public static DeptStatus fromCode(Integer code) {
        if (code != null) {
            for (DeptStatus status : values()) {
                if (status.code == code) {
                    return status;
                }
            }
        }
        throw new InvalidParameterException("status 只允许 0 或 1");
    }
}
