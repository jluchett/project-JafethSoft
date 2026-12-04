package com.jafethsoft.auth.integration;

import com.jafethsoft.shared.config.TimeConfig;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Reloj mutable thread-safe en zona {@code America/Bogota} para pruebas de integracion
 * deterministas de ventanas de tiempo ({@code 15m}, {@code 30m}, {@code 8h}) sin {@code Thread.sleep}.
 */
public final class MutableTestClock extends Clock {

    public static final Instant DEFAULT_INITIAL_INSTANT = Instant.parse("2026-12-04T15:00:00Z");

    private final AtomicReference<Instant> currentInstant;
    private final ZoneId zone;

    public MutableTestClock(Instant initialInstant) {
        this(initialInstant, TimeConfig.BOGOTA_ZONE);
    }

    private MutableTestClock(Instant initialInstant, ZoneId zone) {
        this.currentInstant = new AtomicReference<>(
                Objects.requireNonNull(initialInstant, "initialInstant no puede ser nulo"));
        this.zone = Objects.requireNonNull(zone, "zone no puede ser nulo");
    }

    public void setInstant(Instant instant) {
        currentInstant.set(Objects.requireNonNull(instant, "instant no puede ser nulo"));
    }

    public Instant advance(Duration duration) {
        Objects.requireNonNull(duration, "duration no puede ser nulo");
        return currentInstant.updateAndGet(now -> now.plus(duration));
    }

    public void reset() {
        currentInstant.set(DEFAULT_INITIAL_INSTANT);
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId targetZone) {
        Objects.requireNonNull(targetZone, "targetZone no puede ser nulo");
        if (this.zone.equals(targetZone)) {
            return this;
        }
        return new DelegatingZoneClock(this, targetZone);
    }

    @Override
    public Instant instant() {
        return currentInstant.get();
    }

    private static final class DelegatingZoneClock extends Clock {

        private final MutableTestClock delegate;
        private final ZoneId zone;

        private DelegatingZoneClock(MutableTestClock delegate, ZoneId zone) {
            this.delegate = delegate;
            this.zone = zone;
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId targetZone) {
            return delegate.withZone(targetZone);
        }

        @Override
        public Instant instant() {
            return delegate.instant();
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    public static class TestClockConfig {

        @Bean
        @Primary
        public MutableTestClock mutableTestClock() {
            return new MutableTestClock(DEFAULT_INITIAL_INSTANT);
        }
    }
}
