package com.jafethsoft.auth.application;

import com.jafethsoft.auth.domain.UserAccountPort;
import java.time.Instant;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Servicio transaccional independiente ({@code Propagation.REQUIRES_NEW}) encargado de persistir
 * de forma atomica intentos fallidos/bloqueo temporal y exitos de autenticacion en PostgreSQL
 * sin mantener conexiones abiertas durante la verificacion {@code Argon2id} (ADR-010).
 */
@Service
public class LoginAttemptTracker {

    private final UserAccountPort userAccountPort;

    public LoginAttemptTracker(UserAccountPort userAccountPort) {
        this.userAccountPort = Objects.requireNonNull(userAccountPort, "userAccountPort no puede ser nulo");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int recordFailure(Long userId, Instant now, int maxFailedAttempts, Instant lockUntil) {
        Objects.requireNonNull(userId, "userId no puede ser nulo");
        Objects.requireNonNull(now, "now no puede ser nulo");
        Objects.requireNonNull(lockUntil, "lockUntil no puede ser nulo");
        if (maxFailedAttempts < 1 || maxFailedAttempts > Short.MAX_VALUE) {
            throw new IllegalArgumentException("maxFailedAttempts fuera de rango valido: " + maxFailedAttempts);
        }
        return userAccountPort.recordFailedLoginAttempt(userId, (short) maxFailedAttempts, now, lockUntil);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int recordSuccess(Long userId, Instant now) {
        Objects.requireNonNull(userId, "userId no puede ser nulo");
        Objects.requireNonNull(now, "now no puede ser nulo");
        return userAccountPort.recordSuccessfulLogin(userId, now);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int updatePasswordAndClearMustChange(
            Long userId,
            String passwordHash,
            Instant now,
            Long updatedBy) {
        Objects.requireNonNull(userId, "userId no puede ser nulo");
        Objects.requireNonNull(passwordHash, "passwordHash no puede ser nulo");
        Objects.requireNonNull(now, "now no puede ser nulo");
        return userAccountPort.updatePasswordAndClearMustChange(userId, passwordHash, now, updatedBy);
    }
}
