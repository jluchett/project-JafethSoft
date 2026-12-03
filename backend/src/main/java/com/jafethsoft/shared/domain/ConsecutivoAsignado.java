package com.jafethsoft.shared.domain;

import java.util.Objects;

/**
 * Consecutivo definitivo asignado atomicamente dentro de la transaccion de guardado
 * mediante bloqueo pesimista {@code SELECT ... FOR UPDATE} (ADR-007, CMP-04).
 */
public record ConsecutivoAsignado(
        TipoDocumento tipoDocumento,
        long numero,
        String prefijo,
        String numeroFormateado) {

    public ConsecutivoAsignado {
        Objects.requireNonNull(tipoDocumento, "tipoDocumento no puede ser nulo");
        if (numero <= 0) {
            throw new IllegalArgumentException("numero debe ser mayor a cero");
        }
        Objects.requireNonNull(numeroFormateado, "numeroFormateado no puede ser nulo");
    }

    public static ConsecutivoAsignado of(
            TipoDocumento tipoDocumento,
            long numero,
            String prefijo) {
        return new ConsecutivoAsignado(
                tipoDocumento,
                numero,
                prefijo,
                ConsecutivoProvisional.formatearNumero(prefijo, numero));
    }
}
