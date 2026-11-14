package com.codecodify.crm.core.common.change;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.function.Consumer;

/**
 * 表示更新请求里一个可选字段的传值情况，区分“没传该字段”和“传了值（含 null）”。
 */
public record FieldChange<T>(boolean supplied, T value) {

    private static final FieldChange<?> ABSENT = new FieldChange<>(false, null);

    @SuppressWarnings("unchecked")
    public static <T> FieldChange<T> absent() {
        return (FieldChange<T>) ABSENT;
    }

    public static <T> FieldChange<T> of(T value) {
        return new FieldChange<>(true, value);
    }

    /** 字段明确传入时执行处理逻辑（包含显式传 null 的情况）。 */
    public void ifSupplied(Consumer<? super T> action) {
        if (supplied) {
            action.accept(value);
        }
    }

    /** 传入时返回对应值（可能为 null），未传时返回 null。 */
    public T orElseNull() {
        return supplied ? value : null;
    }

    /** 校验必填更新字段对象本身非空，且不允许显式传 null。 */
    public static void requireNonNull(String field, FieldChange<?> change) {
        require(field, change, false);
    }

    /** 校验可空更新字段对象本身非空，允许显式传 null。 */
    public static void requireNullable(String field, FieldChange<?> change) {
        require(field, change, true);
    }

    private static void require(String field, FieldChange<?> change, boolean nullable) {
        if (change == null) {
            throw new InvalidParameterException(field + " 的 FieldChange 不能为空");
        }
        if (!nullable && change.supplied() && change.value() == null) {
            throw new InvalidParameterException(field + " 不允许为 null");
        }
    }
}
