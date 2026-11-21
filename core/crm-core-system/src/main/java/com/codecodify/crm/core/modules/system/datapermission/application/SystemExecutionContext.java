package com.codecodify.crm.core.modules.system.datapermission.application;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 后台系统任务专用的受限执行上下文。
 * <p>仅允许针对显式列出的 {@code bizType} 跳过用户数据范围过滤，禁止使用通配符或在作用域外滞留；
 * 退出作用域时（含异常路径）在 {@code finally} 中弹出当前栈帧并清理线程局部变量，防止线程池串用。
 */
public final class SystemExecutionContext {

    private static final ThreadLocal<Deque<Set<String>>> SCOPE_STACK = new ThreadLocal<>();

    private SystemExecutionContext() {
    }

    /** 在指定业务类型集合的后台作用域内执行无返回值操作。 */
    public static void runWithBypass(Set<String> allowedBizTypes, Runnable action) {
        if (action == null) {
            throw new InvalidParameterException("系统执行操作不能为空");
        }
        callWithBypass(allowedBizTypes, () -> {
            action.run();
            return null;
        });
    }

    /** 在指定业务类型集合的后台作用域内执行有返回值操作，并确保退出时清理栈帧。 */
    public static <T> T callWithBypass(Set<String> allowedBizTypes, Supplier<T> action) {
        if (action == null) {
            throw new InvalidParameterException("系统执行操作不能为空");
        }
        Set<String> normalized = normalizeBizTypes(allowedBizTypes);
        Deque<Set<String>> stack = SCOPE_STACK.get();
        if (stack == null) {
            stack = new ArrayDeque<>();
            SCOPE_STACK.set(stack);
        }
        stack.push(normalized);
        try {
            return action.get();
        } finally {
            stack.pop();
            if (stack.isEmpty()) {
                SCOPE_STACK.remove();
            }
        }
    }

    /** 判断当前线程最内层系统作用域是否允许跳过指定业务类型的数据权限检查。 */
    public static boolean isBypassAllowedFor(String bizType) {
        if (bizType == null || bizType.isBlank()) {
            return false;
        }
        Deque<Set<String>> stack = SCOPE_STACK.get();
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.peek().contains(bizType.trim());
    }

    private static Set<String> normalizeBizTypes(Set<String> allowedBizTypes) {
        if (allowedBizTypes == null || allowedBizTypes.isEmpty()) {
            throw new InvalidParameterException("allowedBizTypes 不能为空");
        }
        Set<String> result = new LinkedHashSet<>();
        for (String item : allowedBizTypes) {
            if (item == null || item.isBlank()) {
                throw new InvalidParameterException("bizType 不能为空");
            }
            String trimmed = item.trim();
            if ("*".equals(trimmed)) {
                throw new InvalidParameterException("禁止使用通配符 '*' 放行全部业务表");
            }
            result.add(trimmed);
        }
        return Set.copyOf(result);
    }
}
