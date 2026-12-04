package com.jafethsoft.auth.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * Representacion inmutable de dominio de una cuenta de usuario autenticable (ADR-010).
 * Enmascara {@code passwordHash} en {@link #toString()} para evitar exposicion accidental en logs.
 */
public record AuthUserAccount(
        Long id,
        String codigo,
        String nombre,
        String passwordHash,
        RoleInfo rol,
        boolean activo,
        boolean mustChangePassword,
        short failedLoginAttempts,
        Instant lockedUntil,
        Instant lastLoginAt) {

    public AuthUserAccount {
        Objects.requireNonNull(id, "id no puede ser nulo");
        if (codigo == null || codigo.isBlank()) {
            throw new IllegalArgumentException("codigo no puede ser nulo ni vacio");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("nombre no puede ser nulo ni vacio");
        }
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("passwordHash no puede ser nulo ni vacio");
        }
        Objects.requireNonNull(rol, "rol no puede ser nulo");
        if (failedLoginAttempts < 0) {
            throw new IllegalArgumentException("failedLoginAttempts no puede ser negativo");
        }
    }

    public boolean isLockedAt(Instant now) {
        Objects.requireNonNull(now, "now no puede ser nulo");
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    @Override
    public String toString() {
        return "AuthUserAccount[id=" + id
                + ", codigo=" + codigo
                + ", nombre=" + nombre
                + ", passwordHash=****"
                + ", rol=" + rol
                + ", activo=" + activo
                + ", mustChangePassword=" + mustChangePassword
                + ", failedLoginAttempts=" + failedLoginAttempts
                + ", lockedUntil=" + lockedUntil
                + ", lastLoginAt=" + lastLoginAt
                + "]";
    }
}
