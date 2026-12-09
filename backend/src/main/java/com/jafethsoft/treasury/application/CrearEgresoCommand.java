package com.jafethsoft.treasury.application;

import java.math.BigDecimal;

/**
 * Comando inmutable para registrar un nuevo egreso de Caja Menor (ADR-003, ADR-007, DEC-IMPL-17).
 */
public record CrearEgresoCommand(
        String nombre,
        BigDecimal valor,
        String concepto,
        Long numeroProvisionalMostrado,
        long usuarioId,
        String usuarioCodigo,
        String clientIp) {
}
