package com.jafethsoft.auth.domain;

import java.util.Objects;

/**
 * Proyeccion liviana del estado de seguridad de una cuenta de usuario
 * ({@code activo} y {@code must_change_password}) para verificaciones rapidas en filtros.
 */
public record UserAccountStatus(
        Long id,
        boolean activo,
        boolean mustChangePassword) {

    public UserAccountStatus {
        Objects.requireNonNull(id, "id no puede ser nulo");
    }
}
