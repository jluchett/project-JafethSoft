package com.jafethsoft.auth.domain;

import java.util.Objects;

/**
 * Representacion inmutable de dominio de un perfil operativo del catalogo {@code perfiles}.
 */
public record RoleInfo(
        Long id,
        String codigo,
        String nombre,
        String authority) {

    public RoleInfo {
        Objects.requireNonNull(id, "id no puede ser nulo");
        if (codigo == null || codigo.isBlank()) {
            throw new IllegalArgumentException("codigo no puede ser nulo ni vacio");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("nombre no puede ser nulo ni vacio");
        }
        if (authority == null || authority.isBlank()) {
            throw new IllegalArgumentException("authority no puede ser nulo ni vacio");
        }
    }
}
