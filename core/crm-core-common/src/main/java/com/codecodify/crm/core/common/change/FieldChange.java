package com.codecodify.crm.core.common.change;

/**
 * 表示更新请求里一个可选字段的传值情况，区分“没传该字段”和“传了值（含 null）”。
 */
public record FieldChange<T>(boolean supplied, T value) {

    public static <T> FieldChange<T> absent() {
        return new FieldChange<>(false, null);
    }

    public static <T> FieldChange<T> of(T value) {
        return new FieldChange<>(true, value);
    }
}
