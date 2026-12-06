package com.codecodify.crm.core.modules.inquiry.webhook.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.inquiry.InquiryErrorCodes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 基于内存滑动时间窗口（60 秒）的 Webhook 请求限流器，按（渠道标识 + 客户端 IP）维保速率限制（包内可见）。
 */
@Component
@RequiredArgsConstructor
class WebhookRateLimiter {

    private static final long WINDOW_MILLIS = 60_000L;
    private static final int MAX_TRACKED_KEYS = 10_000;

    private final Clock clock;
    private final ConcurrentHashMap<String, Deque<Long>> windows = new ConcurrentHashMap<>();

    void acquireOrThrow(String channelKey, String clientIp, int limitPerMin) {
        if (limitPerMin <= 0) {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_RATE_LIMIT_EXCEEDED);
        }
        long nowMillis = clock.millis();
        long cutoff = nowMillis - WINDOW_MILLIS;
        if (windows.size() > MAX_TRACKED_KEYS) {
            evictExpiredEntries(cutoff);
        }
        String ipPart = (clientIp == null || clientIp.isBlank()) ? "unknown" : clientIp.trim();
        String bucketKey = channelKey + "|" + ipPart;
        Deque<Long> timestamps = windows.computeIfAbsent(bucketKey, _ -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() <= cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= limitPerMin) {
                throw new BusinessException(InquiryErrorCodes.WEBHOOK_RATE_LIMIT_EXCEEDED);
            }
            timestamps.addLast(nowMillis);
        }
    }

    private void evictExpiredEntries(long cutoff) {
        for (var entry : windows.entrySet()) {
            Deque<Long> deque = entry.getValue();
            synchronized (deque) {
                while (!deque.isEmpty() && deque.peekFirst() <= cutoff) {
                    deque.pollFirst();
                }
                if (deque.isEmpty()) {
                    windows.remove(entry.getKey(), deque);
                }
            }
        }
    }
}
