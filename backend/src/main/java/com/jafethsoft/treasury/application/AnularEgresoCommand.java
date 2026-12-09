package com.jafethsoft.treasury.application;

/**
 * Comando inmutable para ejecutar la anulacion auditada de un egreso de Caja Menor (ADR-003, DEC-IMPL-17).
 */
public record AnularEgresoCommand(
        long numero,
        String motivo,
        long usuarioId,
        String usuarioCodigo,
        String clientIp) {
}
