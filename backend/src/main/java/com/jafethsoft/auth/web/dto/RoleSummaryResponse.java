package com.jafethsoft.auth.web.dto;

import com.jafethsoft.auth.domain.RoleInfo;
import java.util.Objects;

/**
 * Resumen inmutable del perfil operativo de un usuario autenticado.
 */
public record RoleSummaryResponse(
        String codigo,
        String nombre,
        String authority) {

    public static RoleSummaryResponse from(RoleInfo roleInfo) {
        Objects.requireNonNull(roleInfo, "roleInfo no puede ser nulo");
        return new RoleSummaryResponse(roleInfo.codigo(), roleInfo.nombre(), roleInfo.authority());
    }
}
