package com.jafethsoft.treasury.web.dto;

import com.jafethsoft.treasury.domain.UsuarioResumen;
import java.util.Objects;

/**
 * Resumen publico inmutable de un usuario en auditoria de egresos (sin hashes ni secretos).
 */
public record UsuarioResumenResponse(
        Long id,
        String codigo,
        String nombre) {

    public static UsuarioResumenResponse from(UsuarioResumen usuario) {
        Objects.requireNonNull(usuario, "usuario no puede ser nulo");
        return new UsuarioResumenResponse(usuario.id(), usuario.codigo(), usuario.nombre());
    }
}
