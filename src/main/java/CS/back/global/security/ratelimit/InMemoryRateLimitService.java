package CS.back.global.security.ratelimit;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Service;

@Service
public class InMemoryRateLimitService {

    private static final int CLEANUP_THRESHOLD = 10_000;

    private final ConcurrentHashMap<String, AtomicInteger> counters = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> windowExpiresAtMs = new ConcurrentHashMap<>();

    public boolean tryAcquire(String bucket, String subject, int maxAttempts, Duration window) {
        if (maxAttempts <= 0) {
            return true;
        }
        long windowMs = Math.max(window.toMillis(), 1L);
        long windowId = System.currentTimeMillis() / windowMs;
        String key = bucket + ":" + subject + ":w:" + windowId;
        maybeCleanup(windowMs * 2);
        return incrementAndCheck(key, maxAttempts, System.currentTimeMillis() + windowMs);
    }

    public boolean tryAcquireDaily(String bucket, String subject, int maxAttempts) {
        if (maxAttempts <= 0) {
            return true;
        }
        String key = bucket + ":" + subject + ":d:" + LocalDate.now();
        maybeCleanup(Duration.ofDays(2).toMillis());
        return incrementAndCheck(key, maxAttempts, System.currentTimeMillis() + Duration.ofDays(2).toMillis());
    }

    /** 오늘 bucket/subject의 성공 횟수가 maxAttempts 이상이면 true (카운트 증가 없음) */
    public boolean isDailyLimitReached(String bucket, String subject, int maxAttempts) {
        if (maxAttempts <= 0) {
            return false;
        }
        String key = bucket + ":" + subject + ":d:" + LocalDate.now();
        AtomicInteger counter = counters.get(key);
        return counter != null && counter.get() >= maxAttempts;
    }

    /** 가입 성공 등 — 실패 시도는 올리지 않고 성공 시에만 호출 */
    public void recordDailySuccess(String bucket, String subject) {
        String key = bucket + ":" + subject + ":d:" + LocalDate.now();
        maybeCleanup(Duration.ofDays(2).toMillis());
        long expiresAtMs = System.currentTimeMillis() + Duration.ofDays(2).toMillis();
        windowExpiresAtMs.putIfAbsent(key, expiresAtMs);
        counters.computeIfAbsent(key, ignored -> new AtomicInteger(0)).incrementAndGet();
    }

    private boolean incrementAndCheck(String key, int maxAttempts, long expiresAtMs) {
        windowExpiresAtMs.putIfAbsent(key, expiresAtMs);
        AtomicInteger counter = counters.computeIfAbsent(key, ignored -> new AtomicInteger(0));
        return counter.incrementAndGet() <= maxAttempts;
    }

    private void maybeCleanup(long maxAgeMs) {
        if (counters.size() < CLEANUP_THRESHOLD) {
            return;
        }
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<String, Long>> iterator = windowExpiresAtMs.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Long> entry = iterator.next();
            if (entry.getValue() < now) {
                counters.remove(entry.getKey());
                iterator.remove();
            }
        }
        if (counters.size() >= CLEANUP_THRESHOLD) {
            Iterator<Map.Entry<String, AtomicInteger>> counterIterator = counters.entrySet().iterator();
            while (counterIterator.hasNext() && counters.size() > CLEANUP_THRESHOLD / 2) {
                Map.Entry<String, AtomicInteger> entry = counterIterator.next();
                Long expiresAt = windowExpiresAtMs.get(entry.getKey());
                if (expiresAt == null || expiresAt < now - maxAgeMs) {
                    windowExpiresAtMs.remove(entry.getKey());
                    counterIterator.remove();
                }
            }
        }
    }
}
