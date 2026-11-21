package com.codecodify.crm.core.modules.system.sensitive.application;

import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;

/**
 * 当前请求的敏感字段脱敏输出模式上下文。
 * <p>未显式设置或值为 null 时默认返回 {@link MaskingMode#ALWAYS_MASKED}，保证未标注接口默认打码输出。
 */
public final class MaskingContextHolder {

    private static final ThreadLocal<MaskingMode> MODE_HOLDER = new ThreadLocal<>();

    private MaskingContextHolder() {
    }

    /** 设置当前线程本次响应的输出模式。 */
    public static void setMode(MaskingMode mode) {
        if (mode == null) {
            MODE_HOLDER.remove();
            return;
        }
        MODE_HOLDER.set(mode);
    }

    /** 读取当前输出模式；未设置时返回 {@link MaskingMode#ALWAYS_MASKED}。 */
    public static MaskingMode getMode() {
        MaskingMode mode = MODE_HOLDER.get();
        return mode == null ? MaskingMode.ALWAYS_MASKED : mode;
    }

    /** 请求结束或异常返回时清理线程上下文，避免线程池复用串用模式。 */
    public static void clear() {
        MODE_HOLDER.remove();
    }
}
