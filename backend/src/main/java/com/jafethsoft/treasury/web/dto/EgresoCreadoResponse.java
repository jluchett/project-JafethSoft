package com.jafethsoft.treasury.web.dto;

import com.jafethsoft.shared.application.MoneyFormatter;
import com.jafethsoft.treasury.application.EgresoCreadoResult;
import com.jafethsoft.treasury.domain.Egreso;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;

/**
 * Respuesta {@code 201 Created} del registro de un nuevo egreso ({@code POST /api/v1/egresos},
 * {@code wave1-openapi-contract.md} §4.2, DEC-IMPL-17).
 */
public record EgresoCreadoResponse(
        Long id,
        Long numero,
        boolean numeroCambioRespectoProvisional,
        String nombre,
        BigDecimal valor,
        long valorVisual,
        String valorFormateado,
        String concepto,
        String letras,
        OffsetDateTime fecha,
        String estado,
        UsuarioResumenResponse creadoPor,
        OffsetDateTime creadoEn,
        AnulacionResponse anulacion) {

    public static EgresoCreadoResponse from(EgresoCreadoResult result, MoneyFormatter moneyFormatter) {
        Objects.requireNonNull(result, "result no puede ser nulo");
        Objects.requireNonNull(moneyFormatter, "moneyFormatter no puede ser nulo");
        Egreso egreso = result.egreso();
        return new EgresoCreadoResponse(
                egreso.id(),
                egreso.numero(),
                result.numeroCambioRespectoProvisional(),
                egreso.nombre(),
                egreso.valor(),
                moneyFormatter.redondearVisual(egreso.valor()),
                moneyFormatter.formatearCopSinDecimales(egreso.valor()),
                egreso.concepto(),
                egreso.letras(),
                egreso.fecha(),
                egreso.estado().name(),
                UsuarioResumenResponse.from(egreso.creadoPor()),
                egreso.creadoEn(),
                AnulacionResponse.from(egreso.anulacion()));
    }
}
