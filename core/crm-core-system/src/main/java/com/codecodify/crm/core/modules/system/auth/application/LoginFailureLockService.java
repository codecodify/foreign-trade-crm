package com.codecodify.crm.core.modules.system.auth.application;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 单实例登录失败计数服务，按用户 ID 维护失败次数和锁定窗口。
 * 读写使用分段并发 Map，正常请求互不阻塞；达到上限时仅按策略淘汰过期或最久条目，不会误封未尝试的新账号。
 */
@Component
public class LoginFailureLockService {

    static final int MAX_CAPACITY = 20_000;

    private final int failureLimit;
    private final long windowSeconds;
    private final ConcurrentHashMap<Long, FailureState> failures = new ConcurrentHashMap<>();
    private final ReentrantLock evictionLock = new ReentrantLock();

    public LoginFailureLockService(SecurityProperties properties) {
        this.failureLimit = properties.getLoginFailureLimit();
        this.windowSeconds = properties.getLoginLockMinutes() * 60L;
    }

    /** 判断账号当前是否处于失败锁定窗口；无记录或已过期直接无锁放行。 */
    public boolean isBlocked(long userId, Instant now) {
        FailureState state = failures.get(userId);
        if (state == null) {
            return false;
        }
        if (!state.expiresAt().isAfter(now)) {
            failures.remove(userId, state);
            return false;
        }
        return state.count() >= failureLimit;
    }

    /** 记录一次认证失败；若已达锁定上限则保留原有截止时刻。 */
    public void recordFailure(long userId, Instant now) {
        if (failures.containsKey(userId)) {
            failures.compute(userId, (key, existing) -> nextState(existing, now));
        } else {
            evictionLock.lock();
            try {
                if (!failures.containsKey(userId) && failures.size() >= MAX_CAPACITY) {
                    evictToMakeRoom(now);
                }
                failures.compute(userId, (key, existing) -> nextState(existing, now));
            } finally {
                evictionLock.unlock();
            }
        }
        if (failures.size() > MAX_CAPACITY) {
            evictionLock.lock();
            try {
                while (failures.size() > MAX_CAPACITY) {
                    if (!evictToMakeRoom(now)) {
                        break;
                    }
                }
            } finally {
                evictionLock.unlock();
            }
        }
    }

    /** 登录成功后清除失败记录。 */
    public void recordSuccess(long userId) {
        failures.remove(userId);
    }

    int trackedCount() {
        return failures.size();
    }

    private FailureState nextState(FailureState existing, Instant now) {
        if (existing == null || !existing.expiresAt().isAfter(now)) {
            return new FailureState(1, now.plusSeconds(windowSeconds));
        }
        if (existing.count() >= failureLimit) {
            return existing;
        }
        return new FailureState(existing.count() + 1, now.plusSeconds(windowSeconds));
    }

    private boolean evictToMakeRoom(Instant now) {
        boolean removed = false;
        for (Map.Entry<Long, FailureState> entry : failures.entrySet()) {
            if (!entry.getValue().expiresAt().isAfter(now)) {
                removed |= failures.remove(entry.getKey(), entry.getValue());
            }
        }
        if (failures.size() < MAX_CAPACITY) {
            return removed || !failures.isEmpty();
        }
        Long unlockedKey = null;
        FailureState unlockedState = null;
        Long lockedKey = null;
        FailureState lockedState = null;
        for (Map.Entry<Long, FailureState> entry : failures.entrySet()) {
            FailureState candidate = entry.getValue();
            if (candidate.count() < failureLimit) {
                if (unlockedState == null || candidate.expiresAt().isBefore(unlockedState.expiresAt())) {
                    unlockedKey = entry.getKey();
                    unlockedState = candidate;
                }
            } else if (lockedState == null || candidate.expiresAt().isBefore(lockedState.expiresAt())) {
                lockedKey = entry.getKey();
                lockedState = candidate;
            }
        }
        if (unlockedKey != null && failures.remove(unlockedKey, unlockedState)) {
            return true;
        }
        if (lockedKey != null && failures.remove(lockedKey, lockedState)) {
            return true;
        }
        return removed;
    }

    private record FailureState(int count, Instant expiresAt) {
    }
}
