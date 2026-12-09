package com.jafethsoft.treasury.web.dto;

import com.jafethsoft.shared.application.MoneyFormatter;
import com.jafethsoft.treasury.domain.EgresoPageResult;
import java.util.List;
import java.util.Objects;

/**
 * Respuesta paginada del listado de egresos de Caja Menor ({@code GET /api/v1/egresos}, DEC-IMPL-17).
 */
public record EgresoPageResponse(
        List<EgresoResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        long totalValorActivoVisual,
        String totalValorActivoFormateado) {

    public EgresoPageResponse {
        Objects.requireNonNull(content, "content no puede ser nulo");
        content = List.copyOf(content);
    }

    public static EgresoPageResponse from(EgresoPageResult pageResult, MoneyFormatter moneyFormatter) {
        Objects.requireNonNull(pageResult, "pageResult no puede ser nulo");
        Objects.requireNonNull(moneyFormatter, "moneyFormatter no puede ser nulo");
        List<EgresoResponse> items = pageResult.content().stream()
                .map(egreso -> EgresoResponse.from(egreso, moneyFormatter))
                .toList();
        return new EgresoPageResponse(
                items,
                pageResult.page(),
                pageResult.size(),
                pageResult.totalElements(),
                pageResult.totalPages(),
                moneyFormatter.redondearVisual(pageResult.totalValorActivo()),
                moneyFormatter.formatearCopSinDecimales(pageResult.totalValorActivo()));
    }
}
