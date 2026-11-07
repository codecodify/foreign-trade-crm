package com.codecodify.crm.core.modules.system.auth.application;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * 单实例的登录失败计数。已解析用户按 ID 共用状态，所有状态变更在短临界区完成。
 * 容量满时保留已有记录，新键等待过期清理释放容量。
 */
@Component
public class LoginFailureLockService {

    private static final int MAX_CAPACITY = 20_000;

    private final int failureLimit;
    private final long windowSeconds;
    private final Map<Long, FailureState> failures = new HashMap<>();
    private Instant nextCleanup = Instant.MIN;

    public LoginFailureLockService(SecurityProperties properties) {
        this.failureLimit = properties.getLoginFailureLimit();
        this.windowSeconds = properties.getLoginLockMinutes() * 60L;
    }

    /** 账号已锁定，或当前没有容量跟踪此账号的新失败记录时，拒绝尝试。 */
    public synchronized boolean isBlocked(long userId, Instant now) {
        cleanUp(now);
        FailureState state = activeState(userId, now);
        return state == null ? failures.size() >= MAX_CAPACITY : state.count() >= failureLimit;
    }

    /** 记录本次失败。已进入锁定窗口的账号保留原截止时刻。 */
    public synchronized void recordFailure(long userId, Instant now) {
        cleanUp(now);
        FailureState state = activeState(userId, now);
        if (state == null && failures.size() >= MAX_CAPACITY
                || state != null && state.count() >= failureLimit) {
            return;
        }
        int count = state == null ? 1 : state.count() + 1;
        failures.put(userId, new FailureState(count, now.plusSeconds(windowSeconds)));
    }

    /** 登录成功清除该账号的失败记录。 */
    public synchronized void recordSuccess(long userId) {
        failures.remove(userId);
    }

    private FailureState activeState(long userId, Instant now) {
        FailureState state = failures.get(userId);
        if (state != null && !state.expiresAt().isAfter(now)) {
            failures.remove(userId);
            return null;
        }
        return state;
    }

    private void cleanUp(Instant now) {
        if (!now.isBefore(nextCleanup)) {
            failures.values().removeIf(state -> !state.expiresAt().isAfter(now));
            nextCleanup = now.plusSeconds(1);
        }
    }

    private record FailureState(int count, Instant expiresAt) {
    }
}
