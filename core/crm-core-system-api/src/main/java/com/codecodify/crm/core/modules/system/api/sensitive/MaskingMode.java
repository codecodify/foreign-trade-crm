package com.codecodify.crm.core.modules.system.api.sensitive;

/**
 * 敏感数据输出模式枚举。
 */
public enum MaskingMode {
    /** 强制打码：无论当前用户是否拥有明文权限均输出脱敏串（用于列表、导出及查重摘要）。 */
    ALWAYS_MASKED,

    /** 按权限输出：若当前用户持有指定明文权限则输出原值，否则打码（用于详情页）。 */
    BY_PERMISSION
}
