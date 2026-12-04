package com.jafethsoft.auth.domain;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

/**
 * Representacion inmutable y serializable de dominio de un perfil operativo del catalogo {@code perfiles}.
 */
public record RoleInfo(
        Long id,
        String codigo,
        String nombre,
        String authority) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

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
