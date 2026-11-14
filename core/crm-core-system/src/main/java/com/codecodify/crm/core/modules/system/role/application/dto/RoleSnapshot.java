package com.codecodify.crm.core.modules.system.role.application.dto;

import java.util.Set;

/** 加行锁读取的角色基础信息，仅包含未删除角色的编码与状态，供预设角色保护与启停判定。 */
public record RoleSnapshot(long id, String code, int dataScope, int status) {

    /** 是否为预置角色编码（五个预置角色不允许删除或改编码）。 */
    public boolean preset() {
        return PRESET_CODES.contains(code);
    }

    /** 是否 BOSS。 */
    public boolean boss() {
        return "BOSS".equals(code);
    }

    public static final java.util.Set<String> PRESET_CODES =
            Set.of("BOSS", "SALES_MANAGER", "SALES", "MERCHANDISER", "FINANCE");
}
