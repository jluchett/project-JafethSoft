package com.jafethsoft.auth.domain;

import java.time.Instant;
import java.util.Optional;

/**
 * Puerto de dominio para persistencia y operaciones atomicas sobre cuentas de usuarios (ADR-010).
 */
public interface UserAccountPort {

    Optional<AuthUserAccount> findByCodigo(String codigo);

    Optional<AuthUserAccount> findById(Long userId);

    Optional<UserAccountStatus> findAccountStatusById(Long userId);

    long countUsers();

    void acquireBootstrapAdvisoryLock();

    boolean insertBootstrapAdminIfAbsent(
            String codigo,
            String nombre,
            String passwordHash,
            String roleAuthority);

    int recordFailedLoginAttempt(Long userId, short maxAttempts, Instant now, Instant lockUntil);

    int recordSuccessfulLogin(Long userId, Instant now);

    int updatePasswordAndClearMustChange(Long userId, String passwordHash, Instant now, Long updatedBy);
}
