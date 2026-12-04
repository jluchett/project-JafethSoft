package com.jafethsoft.auth.web.dto;

import com.jafethsoft.auth.application.JafethUserPrincipal;
import com.jafethsoft.auth.domain.AuthUserAccount;
import java.util.Objects;

/**
 * DTO de salida con la identidad del usuario autenticado para {@code /login} y {@code /me}.
 * Nunca expone entidades JPA ni {@code password_hash}.
 */
public record AuthUserResponse(
        Long id,
        String codigo,
        String nombre,
        RoleSummaryResponse rol,
        boolean mustChangePassword) {

    public static AuthUserResponse from(JafethUserPrincipal principal) {
        Objects.requireNonNull(principal, "principal no puede ser nulo");
        return new AuthUserResponse(
                principal.getId(),
                principal.getCodigo(),
                principal.getNombre(),
                RoleSummaryResponse.from(principal.getRol()),
                principal.isMustChangePassword());
    }

    public static AuthUserResponse from(AuthUserAccount account) {
        Objects.requireNonNull(account, "account no puede ser nulo");
        return new AuthUserResponse(
                account.id(),
                account.codigo(),
                account.nombre(),
                RoleSummaryResponse.from(account.rol()),
                account.mustChangePassword());
    }
}
