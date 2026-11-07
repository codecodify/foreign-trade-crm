package com.codecodify.crm.core.modules.system.user.application.dto;

/**
 * 字段变更三态：{@link #absent()} 表示不修改，{@code of(null)} 表示清空，
 * {@code of(value)} 表示赋新值。
 */
public record FieldChange<T>(boolean supplied, T value) {

    /** 字段未提供。 */
    public static <T> FieldChange<T> absent() {
        return new FieldChange<>(false, null);
    }

    /** 字段已提供，值允许为 null。 */
    public static <T> FieldChange<T> of(T value) {
        return new FieldChange<>(true, value);
    }
}
