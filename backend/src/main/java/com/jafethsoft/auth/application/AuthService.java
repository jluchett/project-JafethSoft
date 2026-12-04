package com.jafethsoft.auth.application;

import com.jafethsoft.auth.config.AuthProperties;
import com.jafethsoft.auth.domain.AuthUserAccount;
import com.jafethsoft.auth.domain.UserAccountPort;
import com.jafethsoft.auth.domain.exception.InvalidCredentialsException;
import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Servicio de casos de uso de autenticacion, consulta de identidad actual y cambio
 * de contraseña (ADR-010, DEC-IMPL-14).
 *
 * <p>Ejecuta {@code Argon2id} fuera de transacciones de escritura en {@link #authenticate}
 * y usa un {@code DUMMY_PASSWORD_HASH} real generado al arranque para mitigar timing attacks
 * y garantizar anti-enumeracion estricta ({@code 401} uniforme).</p>
 */
@Service
public class AuthService {

    public static final int MIN_PASSWORD_LENGTH = 12;
    public static final int MAX_PASSWORD_LENGTH = 128;

    private final UserAccountPort userAccountPort;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptTracker loginAttemptTracker;
    private final SecurityAuditLogger securityAuditLogger;
    private final AuthProperties authProperties;
    private final Clock clock;
    private final String dummyPasswordHash;

    public AuthService(
            UserAccountPort userAccountPort,
            PasswordEncoder passwordEncoder,
            LoginAttemptTracker loginAttemptTracker,
            SecurityAuditLogger securityAuditLogger,
            AuthProperties authProperties,
            Clock clock) {
        this.userAccountPort = Objects.requireNonNull(userAccountPort, "userAccountPort no puede ser nulo");
        this.passwordEncoder = Objects.requireNonNull(passwordEncoder, "passwordEncoder no puede ser nulo");
        this.loginAttemptTracker = Objects.requireNonNull(loginAttemptTracker, "loginAttemptTracker no puede ser nulo");
        this.securityAuditLogger = Objects.requireNonNull(securityAuditLogger, "securityAuditLogger no puede ser nulo");
        this.authProperties = Objects.requireNonNull(authProperties, "authProperties no puede ser nulo");
        this.clock = Objects.requireNonNull(clock, "clock no puede ser nulo");
        this.dummyPasswordHash = Objects.requireNonNull(
                passwordEncoder.encode("jafethsoft-dummy-timing-guard-" + UUID.randomUUID()),
                "dummyPasswordHash no puede ser nulo");
    }

    public JafethUserPrincipal authenticate(String rawCodigo, String rawPassword, String remoteIp) {
        String codigo = rawCodigo != null ? rawCodigo.trim() : "";
        String password = rawPassword != null ? rawPassword : "";
        Instant now = clock.instant();

        Optional<AuthUserAccount> optionalAccount = codigo.isEmpty()
                ? Optional.empty()
                : userAccountPort.findByCodigo(codigo);

        if (optionalAccount.isEmpty()) {
            passwordEncoder.matches(password, dummyPasswordHash);
            securityAuditLogger.logLoginFailed(codigo, "unknown_account", remoteIp);
            throw new InvalidCredentialsException();
        }

        AuthUserAccount account = optionalAccount.get();
        if (!account.activo()) {
            passwordEncoder.matches(password, dummyPasswordHash);
            securityAuditLogger.logLoginFailed(account.codigo(), "inactive_account", remoteIp);
            throw new InvalidCredentialsException();
        }

        if (account.isLockedAt(now)) {
            passwordEncoder.matches(password, dummyPasswordHash);
            securityAuditLogger.logLoginFailed(account.codigo(), "account_locked", remoteIp);
            throw new InvalidCredentialsException();
        }

        boolean passwordMatches = passwordEncoder.matches(password, account.passwordHash());
        if (!passwordMatches) {
            int maxFailedAttempts = authProperties.bruteForce().maxFailedAttempts();
            Instant lockUntil = now.plus(Duration.ofMinutes(authProperties.bruteForce().lockoutMinutes()));
            int updated = loginAttemptTracker.recordFailure(account.id(), now, maxFailedAttempts, lockUntil);

            boolean reachedLockout = false;
            int currentFailedAttempts = account.failedLoginAttempts() + 1;
            if (updated > 0) {
                Optional<AuthUserAccount> refreshed = userAccountPort.findById(account.id());
                if (refreshed.isPresent()) {
                    reachedLockout = refreshed.get().isLockedAt(now);
                    currentFailedAttempts = refreshed.get().failedLoginAttempts();
                } else {
                    reachedLockout = currentFailedAttempts >= maxFailedAttempts;
                }
            }

            if (reachedLockout) {
                securityAuditLogger.logAccountLocked(account.id(), account.codigo(), currentFailedAttempts, remoteIp);
            } else {
                securityAuditLogger.logLoginFailed(account.codigo(), "bad_credentials", remoteIp);
            }
            throw new InvalidCredentialsException();
        }

        int successRows = loginAttemptTracker.recordSuccess(account.id(), now);
        if (successRows == 0) {
            securityAuditLogger.logLoginFailed(account.codigo(), "state_changed_concurrently", remoteIp);
            throw new InvalidCredentialsException();
        }

        securityAuditLogger.logLoginSuccess(account.id(), account.codigo(), account.rol().authority(), remoteIp);
        return JafethUserPrincipal.from(account);
    }

    @Transactional(readOnly = true)
    public AuthUserAccount getCurrentUser(Long userId) {
        Objects.requireNonNull(userId, "userId no puede ser nulo");
        AuthUserAccount account = userAccountPort.findById(userId)
                .orElseThrow(InvalidCredentialsException::new);
        if (!account.activo()) {
            throw new InvalidCredentialsException();
        }
        return account;
    }

    public JafethUserPrincipal changePassword(
            Long userId,
            String currentPassword,
            String newPassword,
            String remoteIp) {
        Objects.requireNonNull(userId, "userId no puede ser nulo");
        validateNewPasswordPolicy(currentPassword, newPassword);

        AuthUserAccount account = userAccountPort.findById(userId)
                .orElseThrow(InvalidCredentialsException::new);
        if (!account.activo()) {
            throw new InvalidCredentialsException();
        }

        if (currentPassword == null || !passwordEncoder.matches(currentPassword, account.passwordHash())) {
            securityAuditLogger.logPasswordChangeFailed(
                    account.id(), account.codigo(), "invalid_current_password", remoteIp);
            throw new InvalidCredentialsException("La contraseña actual es incorrecta.");
        }

        String newHash = Objects.requireNonNull(
                passwordEncoder.encode(newPassword),
                "El codificador no genero un hash valido.");
        Instant now = clock.instant();
        int updated = loginAttemptTracker.updatePasswordAndClearMustChange(userId, newHash, now, userId);
        if (updated == 0) {
            securityAuditLogger.logPasswordChangeFailed(
                    account.id(), account.codigo(), "account_inactive", remoteIp);
            throw new InvalidCredentialsException();
        }

        securityAuditLogger.logPasswordChanged(account.id(), account.codigo(), remoteIp);
        return JafethUserPrincipal.from(account).withMustChangePassword(false);
    }

    private void validateNewPasswordPolicy(String currentPassword, String newPassword) {
        if (newPassword == null || newPassword.isBlank()) {
            throw new ValidationDomainException(
                    "newPassword",
                    "La nueva contraseña es obligatoria y no puede estar compuesta solo por espacios.");
        }
        if (newPassword.length() < MIN_PASSWORD_LENGTH || newPassword.length() > MAX_PASSWORD_LENGTH) {
            throw new ValidationDomainException(
                    "newPassword",
                    "La nueva contraseña debe tener entre " + MIN_PASSWORD_LENGTH + " y "
                            + MAX_PASSWORD_LENGTH + " caracteres.");
        }
        if (newPassword.equals(currentPassword)) {
            throw new ValidationDomainException(
                    "newPassword",
                    "La nueva contraseña debe ser distinta a la contraseña actual.");
        }
    }
}
