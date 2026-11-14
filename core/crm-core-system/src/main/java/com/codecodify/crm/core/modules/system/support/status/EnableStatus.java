package com.codecodify.crm.core.modules.system.support.status;

/**
 * 启停状态通用常量（0 表示启用，1 表示禁用），供各子域应用层和持久化层共用。
 */
public final class EnableStatus {

    public static final int ENABLED = 0;
    public static final int DISABLED = 1;

    private EnableStatus() {
    }

    public static boolean isValid(Integer status) {
        return status != null && (status == ENABLED || status == DISABLED);
    }

    public static boolean isEnabled(Integer status) {
        return status != null && status == ENABLED;
    }

    public static boolean isDisabled(Integer status) {
        return status != null && status == DISABLED;
    }
}
