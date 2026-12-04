package com.jafethsoft.auth.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

/**
 * Propiedades tipadas de autenticacion, bootstrap seguro, cookies, CORS, sesion,
 * proteccion contra fuerza bruta y rate limiting bajo el prefijo {@code app.auth} (ADR-010).
 *
 * <p>No define valores por defecto de contraseñas ni secretos y enmascara
 * {@code adminPassword} en {@link Bootstrap#toString()}.</p>
 */
@ConfigurationProperties(prefix = "app.auth")
public record AuthProperties(
        Bootstrap bootstrap,
        Cookie cookie,
        Cors cors,
        Session session,
        BruteForce bruteForce,
        RateLimit rateLimit) {

    public AuthProperties {
        bootstrap = bootstrap != null ? bootstrap : new Bootstrap(true, null, null, null);
        cookie = cookie != null ? cookie : new Cookie(false, "Lax");
        cors = cors != null ? cors : new Cors(List.of());
        session = session != null ? session : new Session(8);
        bruteForce = bruteForce != null ? bruteForce : new BruteForce(5, 15);
        rateLimit = rateLimit != null ? rateLimit : new RateLimit(20, 15, 10_000);
    }

    public record Bootstrap(
            boolean enabled,
            String adminCode,
            String adminName,
            String adminPassword) {

        @Override
        public String toString() {
            return "Bootstrap[enabled=" + enabled
                    + ", adminCode=" + adminCode
                    + ", adminName=" + adminName
                    + ", adminPassword=****]";
        }
    }

    public record Cookie(
            boolean secure,
            String sameSite) {

        public Cookie {
            sameSite = (sameSite == null || sameSite.isBlank()) ? "Lax" : sameSite;
        }
    }

    public record Cors(
            List<String> allowedOrigins) {

        public Cors {
            allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
        }
    }

    public record Session(
            int maxAbsoluteHours,
            Duration idleTimeout) {

        public static final Duration DEFAULT_IDLE_TIMEOUT = Duration.ofMinutes(30);

        @ConstructorBinding
        public Session {
            idleTimeout = idleTimeout != null ? idleTimeout : DEFAULT_IDLE_TIMEOUT;
        }

        public Session(int maxAbsoluteHours) {
            this(maxAbsoluteHours, DEFAULT_IDLE_TIMEOUT);
        }
    }

    public record BruteForce(
            int maxFailedAttempts,
            int lockoutMinutes) {

        public BruteForce {
            if (maxFailedAttempts < 1 || maxFailedAttempts > Short.MAX_VALUE) {
                throw new IllegalArgumentException(
                        "app.auth.brute-force.max-failed-attempts debe estar entre 1 y " + Short.MAX_VALUE);
            }
            if (lockoutMinutes < 1) {
                throw new IllegalArgumentException(
                        "app.auth.brute-force.lockout-minutes debe ser >= 1");
            }
        }
    }

    public record RateLimit(
            int ipMaxAttempts,
            int ipWindowMinutes,
            int maxTrackedIps) {
    }
}
