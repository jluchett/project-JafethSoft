package com.jafethsoft.treasury.application;

import com.jafethsoft.treasury.domain.Egreso;
import java.util.Objects;

/**
 * Resultado inmutable de la creacion de un egreso, indicando si el consecutivo definitivo asignado
 * difiere del numero provisional que se mostro inicialmente en la interfaz (ADR-007).
 */
public record EgresoCreadoResult(
        Egreso egreso,
        boolean numeroCambioRespectoProvisional) {

    public EgresoCreadoResult {
        Objects.requireNonNull(egreso, "egreso no puede ser nulo");
    }
}
