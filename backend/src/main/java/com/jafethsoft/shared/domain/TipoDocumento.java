package com.jafethsoft.shared.domain;

/**
 * Catalogo cerrado de tipos de documento controlados en {@code control_consecutivos}
 * (migracion Flyway V1, ADR-007).
 */
public enum TipoDocumento {
    CAJA_MENOR,
    FACTURA,
    CLIENTE,
    INGRESO
}
