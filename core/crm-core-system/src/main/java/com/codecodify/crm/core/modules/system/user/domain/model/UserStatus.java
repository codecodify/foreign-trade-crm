package com.codecodify.crm.core.modules.system.user.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/** 用户状态；禁用仍表示用户存在，历史资料保留，不等于逻辑删除。 */
public enum UserStatus {
    /** 启用。 */
    ENABLED(0),
    /** 禁用（离职冻结）。 */
    DISABLED(1);

    /** 持久化编码。 */
    private final int code;

    UserStatus(int code) {
        this.code = code;
    }

    /** 返回持久化编码。 */
    public int code() {
        return code;
    }

    /** 按编码解析状态，非法编码报错。 */
    public static UserStatus fromCode(Integer code) {
        if (code != null) {
            for (UserStatus status : values()) {
                if (status.code == code) {
                    return status;
                }
            }
        }
        throw new InvalidParameterException("status 只允许 0 或 1");
    }
}
