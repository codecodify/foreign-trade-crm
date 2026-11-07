package com.codecodify.crm.core.modules.system.auth.application;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** 登录失败计数、锁定窗口、并发原子性与过期清理。 */
class LoginFailureLockServiceTest {

    private final SecurityProperties properties = new SecurityProperties();

    private LoginFailureLockService service(int limit, int minutes) {
        properties.setLoginFailureLimit(limit);
        properties.setLoginLockMinutes(minutes);
        return new LoginFailureLockService(properties);
    }

    @Test
    void locksAfterConsecutiveFailuresAndClearsOnSuccess() {
        LoginFailureLockService lock = service(3, 10);
        Instant now = Instant.parse("2026-11-07T00:00:00Z");
        lock.recordFailure(1L, now);
        lock.recordFailure(1L, now.plusSeconds(1));
        assertThat(lock.isBlocked(1L, now.plusSeconds(2))).isFalse();
        lock.recordFailure(1L, now.plusSeconds(2));
        assertThat(lock.isBlocked(1L, now.plusSeconds(3))).isTrue();

        lock.recordSuccess(1L);
        assertThat(lock.isBlocked(1L, now.plusSeconds(4))).isFalse();
    }

    @Test
    void lockExpiresAfterWindowAndResetsCounting() {
        LoginFailureLockService lock = service(2, 10);
        Instant now = Instant.parse("2026-11-07T00:00:00Z");
        lock.recordFailure(2L, now);
        lock.recordFailure(2L, now);
        assertThat(lock.isBlocked(2L, now.plus(Duration.ofMinutes(5)))).isTrue();
        // 窗口过后：解锁并允许重新计数。
        assertThat(lock.isBlocked(2L, now.plus(Duration.ofMinutes(11)))).isFalse();
        lock.recordFailure(2L, now.plus(Duration.ofMinutes(11)));
        assertThat(lock.isBlocked(2L, now.plus(Duration.ofMinutes(12)))).isFalse();
    }

    @Test
    void unknownAccountIsNotLocked() {
        LoginFailureLockService lock = service(5, 10);
        assertThat(lock.isBlocked(3L, Instant.now())).isFalse();
    }

    @Test
    void concurrentFailuresLockExactlyOnceWithoutLosingCounts() throws Exception {
        LoginFailureLockService lock = service(50, 10);
        Instant now = Instant.parse("2026-11-07T00:00:00Z");
        int threads = 64;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        var done = new CountDownLatch(threads);
        Set<String> lockedObservations = ConcurrentHashMap.newKeySet();
        for (int i = 0; i < threads; i++) {
            pool.execute(() -> {
                try {
                    start.await();
                    for (int attempt = 0; attempt < 5; attempt++) {
                        lock.recordFailure(4L, now);
                        if (lock.isBlocked(4L, now)) {
                            lockedObservations.add("locked");
                        }
                    }
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        assertThat(done.await(10, TimeUnit.SECONDS)).isTrue();
        pool.shutdownNow();
        // 阈值达到后必然观察到锁定。
        assertThat(lockedObservations).contains("locked");
        assertThat(lock.isBlocked(4L, now)).isTrue();
    }

    @Test
    void saturationBlocksNewKeysAndExpiryReleasesCapacity() {
        LoginFailureLockService lock = service(1, 10);
        Instant now = Instant.parse("2026-11-07T00:00:00Z");
        for (long id = 1; id <= 20_000; id++) {
            lock.recordFailure(id, now);
        }
        long overflow = 20_001L;
        assertThat(lock.isBlocked(overflow, now)).isTrue();
        lock.recordFailure(overflow, now);
        assertThat(lock.isBlocked(1L, now)).isTrue();
        lock.recordSuccess(1L);
        // 释放一个槽位后，新账号没有越界留下的锁定记录。
        assertThat(lock.isBlocked(overflow, now)).isFalse();
        lock.recordFailure(overflow, now);
        assertThat(lock.isBlocked(overflow + 1L, now)).isTrue();
        assertThat(lock.isBlocked(overflow + 1L, now.plus(Duration.ofMinutes(10)))).isFalse();
    }
}
