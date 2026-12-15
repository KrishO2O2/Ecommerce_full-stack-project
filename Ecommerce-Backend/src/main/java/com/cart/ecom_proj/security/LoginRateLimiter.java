package com.cart.ecom_proj.security;

import com.cart.ecom_proj.config.AuthProperties;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;

@Component
public class LoginRateLimiter {

    private final ConcurrentMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final int requestsPerMinute;

    public LoginRateLimiter(AuthProperties properties) {
        this.requestsPerMinute = Math.max(1, properties.getLoginRateLimitPerMinute());
    }

    public record RateLimitResult(boolean allowed, long retryAfterSeconds) {
    }

    public RateLimitResult tryConsume(String clientKey) {
        Bucket bucket = buckets.computeIfAbsent(clientKey, k -> createNewBucket());
        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            return new RateLimitResult(true, 0);
        }
        long waitSeconds = Math.max(1L,
                TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()) + 1L);
        return new RateLimitResult(false, waitSeconds);
    }

    private Bucket createNewBucket() {
        Bandwidth limit = Bandwidth.builder()
                .capacity(requestsPerMinute)
                .refillGreedy(requestsPerMinute, Duration.ofMinutes(1))
                .build();
        return Bucket.builder().addLimit(limit).build();
    }
}
