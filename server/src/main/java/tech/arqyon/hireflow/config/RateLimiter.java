package tech.arqyon.hireflow.config;

import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * In-memory token bucket, one bucket per key, refilled continuously
 * over one minute. Single-instance limiter: when the API scales to
 * more than one copy this moves to Redis so limits stay global.
 */
@Component
public class RateLimiter {

    public record Result(boolean allowed, long retryAfterSeconds) {
    }

    private static final class Bucket {
        private double tokens;
        private long lastRefillMillis;

        Bucket(double tokens, long nowMillis) {
            this.tokens = tokens;
            this.lastRefillMillis = nowMillis;
        }
    }

    private final ConcurrentHashMap<String, Bucket> buckets =
        new ConcurrentHashMap<>();

    public Result tryAcquire(String key, int limitPerMinute) {
        return tryAcquire(key, limitPerMinute,
            System.currentTimeMillis());
    }

    Result tryAcquire(String key, int limitPerMinute, long nowMillis) {
        Bucket bucket = buckets.computeIfAbsent(key,
            k -> new Bucket(limitPerMinute, nowMillis));
        synchronized (bucket) {
            double refillPerMillis = limitPerMinute / 60_000.0;
            long elapsed = Math.max(0, nowMillis
                - bucket.lastRefillMillis);
            bucket.tokens = Math.min(limitPerMinute,
                bucket.tokens + elapsed * refillPerMillis);
            bucket.lastRefillMillis = nowMillis;
            if (bucket.tokens >= 1.0) {
                bucket.tokens -= 1.0;
                return new Result(true, 0);
            }
            double missing = 1.0 - bucket.tokens;
            long retry = (long) Math.ceil(
                missing / refillPerMillis / 1000.0);
            return new Result(false, Math.max(retry, 1));
        }
    }
}
