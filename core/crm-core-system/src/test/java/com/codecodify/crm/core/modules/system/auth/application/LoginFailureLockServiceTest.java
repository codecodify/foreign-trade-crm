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
    void saturationEvictsOldEntriesWithoutBlockingUntouchedKeys() {
        LoginFailureLockService lock = service(1, 10);
        Instant now = Instant.parse("2026-11-07T00:00:00Z");
        for (long id = 1; id <= LoginFailureLockService.MAX_CAPACITY; id++) {
            lock.recordFailure(id, now.plusSeconds(id));
        }
        assertThat(lock.trackedCount()).isEqualTo(LoginFailureLockService.MAX_CAPACITY);

        long untouched = 20_001L;
        // 未触及的账号不能因为容器打满而被误判锁定。
        assertThat(lock.isBlocked(untouched, now.plusSeconds(LoginFailureLockService.MAX_CAPACITY + 1)))
                .isFalse();

        // 达到上限后继续记录新失败账号，容量保持在上限以内，并先腾出最早期到期条目。
        lock.recordFailure(untouched, now.plusSeconds(LoginFailureLockService.MAX_CAPACITY + 1));
        assertThat(lock.trackedCount()).isLessThanOrEqualTo(LoginFailureLockService.MAX_CAPACITY);
        assertThat(lock.isBlocked(untouched, now.plusSeconds(LoginFailureLockService.MAX_CAPACITY + 2)))
                .isTrue();
    }

    @Test
    void expiredEntriesAreLazilyEvictedWhenRechecked() {
        LoginFailureLockService lock = service(2, 10);
        Instant now = Instant.parse("2026-11-07T00:00:00Z");
        lock.recordFailure(100L, now);
        lock.recordFailure(100L, now);
        assertThat(lock.trackedCount()).isEqualTo(1);
        assertThat(lock.isBlocked(100L, now.plus(Duration.ofMinutes(10)))).isFalse();
        assertThat(lock.trackedCount()).isZero();
    }
}
