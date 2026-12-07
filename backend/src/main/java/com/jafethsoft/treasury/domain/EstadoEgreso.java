package com.jafethsoft.treasury.domain;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;

/**
 * Estados validos de un egreso de Caja Menor en {@code caja_menor} (ADR-003).
 */
public enum EstadoEgreso {

    ACTIVO,
    ANULADO;

    public static EstadoEgreso fromCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationDomainException(
                    "estado",
                    "El estado del egreso es obligatorio y debe ser ACTIVO o ANULADO.");
        }
        return switch (raw.strip()) {
            case "ACTIVO" -> ACTIVO;
            case "ANULADO" -> ANULADO;
            default -> throw new ValidationDomainException(
                    "estado",
                    "Estado de egreso invalido. Valores permitidos: ACTIVO, ANULADO.");
        };
    }
}
