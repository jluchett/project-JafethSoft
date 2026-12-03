package com.jafethsoft.shared.domain;

import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * Puerto de dominio para la consulta y asignacion atomica de consecutivos en
 * {@code control_consecutivos} (ADR-007).
 */
public interface ConsecutiveControlPort {

    /**
     * Consulta el estado vigente del consecutivo sin bloquear la fila.
     */
    Optional<ConsecutivoEstado> findByTipoDocumento(TipoDocumento tipoDocumento);

    /**
     * Bloquea la fila con {@code SELECT ... FOR UPDATE}, incrementa {@code ultimo_numero}
     * en 1 y actualiza {@code updated_at} dentro de la transaccion activa del llamador.
     */
    Optional<ConsecutivoAsignado> lockAndIncrement(TipoDocumento tipoDocumento, OffsetDateTime updatedAt);
}
