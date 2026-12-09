package com.jafethsoft.treasury.web.dto;

import com.jafethsoft.shared.domain.ConsecutivoProvisional;
import java.util.Objects;

/**
 * Respuesta de consulta del siguiente numero provisional de Caja Menor sin bloqueo ni reserva (ADR-007).
 */
public record ProvisionalConsecutivoResponse(
        String tipoDocumento,
        long numeroProvisional,
        boolean esProvisional) {

    public static ProvisionalConsecutivoResponse from(ConsecutivoProvisional provisional) {
        Objects.requireNonNull(provisional, "provisional no puede ser nulo");
        return new ProvisionalConsecutivoResponse(
                provisional.tipoDocumento().name(),
                provisional.numeroProvisional(),
                true);
    }
}
