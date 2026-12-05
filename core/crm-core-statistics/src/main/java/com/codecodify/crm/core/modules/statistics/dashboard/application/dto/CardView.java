package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.util.Objects;

/**
 * 看板卡片：当前用户有查看权限时携带数据（{@code permitted = true}），无权查看时只有 {@code permitted = false} 且数据为空。
 */
public record CardView<T>(boolean permitted, T data) {

    public CardView {
        if (permitted) {
            Objects.requireNonNull(data, "有查看权限的卡片必须携带数据");
        }
    }

    public static <T> CardView<T> of(T data) {
        return new CardView<>(true, data);
    }

    public static <T> CardView<T> denied() {
        return new CardView<>(false, null);
    }
}
