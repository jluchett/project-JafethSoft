package com.jafethsoft.shared.domain;

import java.util.Objects;

/**
 * Estado actual persistido en {@code control_consecutivos} para un tipo de documento.
 */
public record ConsecutivoEstado(
        TipoDocumento tipoDocumento,
        long ultimoNumero,
        String prefijo) {

    public ConsecutivoEstado {
        Objects.requireNonNull(tipoDocumento, "tipoDocumento no puede ser nulo");
        if (ultimoNumero < 0) {
            throw new IllegalArgumentException("ultimoNumero no puede ser negativo");
        }
    }
}
