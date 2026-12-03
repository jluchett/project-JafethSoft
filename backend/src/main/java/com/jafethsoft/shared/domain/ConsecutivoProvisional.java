package com.jafethsoft.shared.domain;

import java.util.Objects;

/**
 * Consecutivo provisional consultado sin bloqueo ni reserva previa (ADR-007, CMP-04).
 */
public record ConsecutivoProvisional(
        TipoDocumento tipoDocumento,
        long numeroProvisional,
        String prefijo,
        String numeroFormateado) {

    public ConsecutivoProvisional {
        Objects.requireNonNull(tipoDocumento, "tipoDocumento no puede ser nulo");
        if (numeroProvisional <= 0) {
            throw new IllegalArgumentException("numeroProvisional debe ser mayor a cero");
        }
        Objects.requireNonNull(numeroFormateado, "numeroFormateado no puede ser nulo");
    }

    public static ConsecutivoProvisional of(
            TipoDocumento tipoDocumento,
            long numeroProvisional,
            String prefijo) {
        return new ConsecutivoProvisional(
                tipoDocumento,
                numeroProvisional,
                prefijo,
                formatearNumero(prefijo, numeroProvisional));
    }

    public static String formatearNumero(String prefijo, long numero) {
        return prefijo != null ? prefijo + numero : String.valueOf(numero);
    }
}
