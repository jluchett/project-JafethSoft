package com.jafethsoft.treasury.web.dto;

import com.jafethsoft.treasury.domain.AnulacionInfo;
import java.time.OffsetDateTime;

/**
 * Bloque de auditoria de anulacion expuesto en DTOs de egresos cuando {@code estado == "ANULADO"}.
 */
public record AnulacionResponse(
        UsuarioResumenResponse anuladoPor,
        OffsetDateTime anuladoEn,
        String motivo) {

    public static AnulacionResponse from(AnulacionInfo info) {
        if (info == null) {
            return null;
        }
        return new AnulacionResponse(
                UsuarioResumenResponse.from(info.anuladoPor()),
                info.anuladoEn(),
                info.motivo());
    }
}
