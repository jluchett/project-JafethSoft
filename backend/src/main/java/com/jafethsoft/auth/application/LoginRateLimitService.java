package com.jafethsoft.auth.application;

import com.jafethsoft.auth.config.AuthProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Service;

/**
 * Rate limiter de ventana deslizante en memoria por direccion IP para {@code POST /api/v1/auth/login}
 * (ADR-010, DEC-IMPL-14): {@code 20 req / 15 min} por defecto, {@link Clock} inyectable,
 * concurrencia segura, purga de ventanas expiradas y cota maxima determinista de entradas
 * ({@code maxTrackedIps = 10_000}) con eviction contra OOM.
 */
@Service
public class LoginRateLimitService {

    private final Clock clock;
    private final int maxAttempts;
    private final Duration windowDuration;
    private final int maxTrackedIps;

    private final ReentrantLock lock = new ReentrantLock();
    private final LinkedHashMap<String, Deque<Instant>> attemptsByIp = new LinkedHashMap<>(64, 0.75f, true);

    public LoginRateLimitService(AuthProperties authProperties, Clock clock) {
        Objects.requireNonNull(authProperties, "authProperties no puede ser nulo");
        this.clock = Objects.requireNonNull(clock, "clock no puede ser nulo");

        AuthProperties.RateLimit config = authProperties.rateLimit();
        if (config.ipMaxAttempts() < 1) {
            throw new IllegalArgumentException("app.auth.rate-limit.ip-max-attempts debe ser >= 1");
        }
        if (config.ipWindowMinutes() < 1) {
            throw new IllegalArgumentException("app.auth.rate-limit.ip-window-minutes debe ser >= 1");
        }
        if (config.maxTrackedIps() < 1) {
            throw new IllegalArgumentException("app.auth.rate-limit.max-tracked-ips debe ser >= 1");
        }

        this.maxAttempts = config.ipMaxAttempts();
        this.windowDuration = Duration.ofMinutes(config.ipWindowMinutes());
        this.maxTrackedIps = config.maxTrackedIps();
    }

    public RateLimitDecision checkAndRecord(String remoteIp) {
        String key = (remoteIp == null || remoteIp.isBlank()) ? "unknown" : remoteIp.trim();
        Instant now = clock.instant();
        Instant cutoff = now.minus(windowDuration);

        lock.lock();
        try {
            Deque<Instant> timestamps = attemptsByIp.get(key);
            if (timestamps != null) {
                pruneExpired(timestamps, cutoff);
                if (timestamps.size() >= maxAttempts) {
                    Instant oldest = timestamps.peekFirst();
                    long millisRemaining = oldest != null
                            ? Duration.between(now, oldest.plus(windowDuration)).toMillis()
                            : 1000L;
                    long retryAfterSeconds = Math.max(1L, (millisRemaining + 999L) / 1000L);
                    return RateLimitDecision.rejected(retryAfterSeconds);
                }
                timestamps.addLast(now);
                return RateLimitDecision.permit();
            }

            if (attemptsByIp.size() >= maxTrackedIps) {
                purgeExpiredEntries(cutoff);
                while (attemptsByIp.size() >= maxTrackedIps) {
                    Iterator<Map.Entry<String, Deque<Instant>>> iterator = attemptsByIp.entrySet().iterator();
                    if (!iterator.hasNext()) {
                        break;
                    }
                    iterator.next();
                    iterator.remove();
                }
            }

            Deque<Instant> newWindow = new ArrayDeque<>(Math.min(maxAttempts, 32));
            newWindow.addLast(now);
            attemptsByIp.put(key, newWindow);
            return RateLimitDecision.permit();
        } finally {
            lock.unlock();
        }
    }

    public int getTrackedIpCount() {
        lock.lock();
        try {
            return attemptsByIp.size();
        } finally {
            lock.unlock();
        }
    }

    public void clear() {
        lock.lock();
        try {
            attemptsByIp.clear();
        } finally {
            lock.unlock();
        }
    }

    private void pruneExpired(Deque<Instant> timestamps, Instant cutoff) {
        while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
            timestamps.pollFirst();
        }
    }

    private void purgeExpiredEntries(Instant cutoff) {
        Iterator<Map.Entry<String, Deque<Instant>>> iterator = attemptsByIp.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Deque<Instant>> entry = iterator.next();
            Deque<Instant> timestamps = entry.getValue();
            pruneExpired(timestamps, cutoff);
            if (timestamps.isEmpty()) {
                iterator.remove();
            }
        }
    }

    public record RateLimitDecision(boolean allowed, long retryAfterSeconds) {

        public static RateLimitDecision permit() {
            return new RateLimitDecision(true, 0L);
        }

        public static RateLimitDecision rejected(long retryAfterSeconds) {
            return new RateLimitDecision(false, Math.max(1L, retryAfterSeconds));
        }
    }
}
