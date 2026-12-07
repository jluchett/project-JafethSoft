package com.jafethsoft.treasury.domain;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.time.OffsetDateTime;

/**
 * Estado bloqueado de una fila de {@code caja_menor} obtenida mediante {@code SELECT ... FOR UPDATE}
 * para serializar transiciones de estado como la anulacion auditada (ADR-003, ADR-007).
 */
public record LockedEgresoState(
        Long id,
        Long numero,
        EstadoEgreso estado,
        OffsetDateTime creadoEn) {

    public LockedEgresoState {
        if (id == null || id <= 0L) {
            throw new ValidationDomainException("id", "El identificador del egreso debe ser mayor que cero.");
        }
        if (numero == null || numero <= 0L) {
            throw new ValidationDomainException("numero", "El numero del egreso debe ser mayor que cero.");
        }
        if (estado == null) {
            throw new ValidationDomainException("estado", "El estado del egreso es obligatorio.");
        }
        if (creadoEn == null) {
            throw new ValidationDomainException("creadoEn", "La fecha de creacion del egreso es obligatoria.");
        }
    }
}
