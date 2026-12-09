package com.jafethsoft.treasury.web.dto;

import com.jafethsoft.shared.application.MoneyFormatter;
import com.jafethsoft.treasury.domain.Egreso;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;

/**
 * Representacion REST completa de un egreso de Caja Menor ({@code wave1-openapi-contract.md} §4, DEC-IMPL-17).
 */
public record EgresoResponse(
        Long id,
        Long numero,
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

    public static EgresoResponse from(Egreso egreso, MoneyFormatter moneyFormatter) {
        Objects.requireNonNull(egreso, "egreso no puede ser nulo");
        Objects.requireNonNull(moneyFormatter, "moneyFormatter no puede ser nulo");
        return new EgresoResponse(
                egreso.id(),
                egreso.numero(),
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
