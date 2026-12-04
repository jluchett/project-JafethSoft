package com.jafethsoft.auth.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.jafethsoft.auth.config.AuthProperties;
import com.jafethsoft.shared.config.TimeConfig;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

/**
 * Pruebas unitarias de {@link LoginRateLimitService} (ADR-010, DEC-IMPL-14):
 * ventana deslizante 20 req / 15 min, calculo Retry-After >= 1, expiracion por Clock
 * inyectable y cota maxima determinista contra OOM.
 */
class LoginRateLimitServiceTest {

    @Test
    void shouldAllowUpToMaxAttemptsRejectNextWithRetryAfterAndRecoverAfterWindowExpires() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-04T15:00:00Z"));
        LoginRateLimitService limiter = new LoginRateLimitService(rateLimitProps(20, 15, 10_000), clock);

        for (int i = 1; i <= 20; i++) {
            LoginRateLimitService.RateLimitDecision decision = limiter.checkAndRecord("192.168.1.10");
            assertThat(decision.allowed()).as("Intento %d debe permitirse", i).isTrue();
        }

        LoginRateLimitService.RateLimitDecision blocked = limiter.checkAndRecord("192.168.1.10");
        assertThat(blocked.allowed()).isFalse();
        assertThat(blocked.retryAfterSeconds()).isGreaterThanOrEqualTo(1L).isLessThanOrEqualTo(900L);

        // Otra IP debe operar independientemente
        assertThat(limiter.checkAndRecord("192.168.1.11").allowed()).isTrue();

        // Avanzar reloj mas alla de la ventana de 15 minutos libera la IP bloqueada
        clock.advance(Duration.ofMinutes(15).plusSeconds(1));
        assertThat(limiter.checkAndRecord("192.168.1.10").allowed()).isTrue();
    }

    @Test
    void shouldEnforceMaxTrackedIpsBoundDeterministicallyAgainstOom() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-04T15:00:00Z"));
        LoginRateLimitService limiter = new LoginRateLimitService(rateLimitProps(5, 15, 3), clock);

        limiter.checkAndRecord("10.0.0.1");
        limiter.checkAndRecord("10.0.0.2");
        limiter.checkAndRecord("10.0.0.3");
        assertThat(limiter.getTrackedIpCount()).isEqualTo(3);

        // Al exceder la cota maxima de 3 IPs, debe expulsar la entrada mas antigua y mantener cota <= 3
        limiter.checkAndRecord("10.0.0.4");
        limiter.checkAndRecord("10.0.0.5");
        assertThat(limiter.getTrackedIpCount()).isEqualTo(3);

        // Purga de entradas expiradas antes de expulsar entradas activas
        clock.advance(Duration.ofMinutes(16));
        limiter.checkAndRecord("10.0.0.6");
        assertThat(limiter.getTrackedIpCount()).isEqualTo(1);
    }

    private AuthProperties rateLimitProps(int maxAttempts, int windowMinutes, int maxTrackedIps) {
        return new AuthProperties(
                new AuthProperties.Bootstrap(false, null, null, null),
                new AuthProperties.Cookie(false, "Lax"),
                new AuthProperties.Cors(List.of()),
                new AuthProperties.Session(8),
                new AuthProperties.BruteForce(5, 15),
                new AuthProperties.RateLimit(maxAttempts, windowMinutes, maxTrackedIps));
    }

    private static final class MutableClock extends Clock {

        private final AtomicReference<Instant> current;

        MutableClock(Instant initial) {
            this.current = new AtomicReference<>(initial);
        }

        void advance(Duration duration) {
            current.updateAndGet(instant -> instant.plus(duration));
        }

        @Override
        public ZoneId getZone() {
            return TimeConfig.BOGOTA_ZONE;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current.get();
        }
    }
}
