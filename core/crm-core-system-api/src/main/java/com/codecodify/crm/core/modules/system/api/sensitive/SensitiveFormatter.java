package com.codecodify.crm.core.modules.system.api.sensitive;

/**
 * 敏感字段脱敏格式化对外接口，供序列化组件与导出功能统一调用。
 */
public interface SensitiveFormatter {

    /**
     * 对敏感字符串进行脱敏格式化。
     *
     * @param type       敏感字段类型
     * @param value      原始明文字符串（为 null 时返回 null）
     * @param mode       输出模式（ALWAYS_MASKED 或 BY_PERMISSION，null 按 ALWAYS_MASKED 处理）
     * @param permission 允许查看明文的权限串（可为 null 或空）
     * @return 格式化后的字符串（明文或打码遮罩串）
     */
    String format(SensitiveType type, String value, MaskingMode mode, String permission);

    /** 默认强制打码便捷格式化。 */
    default String format(SensitiveType type, String value) {
        return format(type, value, MaskingMode.ALWAYS_MASKED, null);
    }
}
