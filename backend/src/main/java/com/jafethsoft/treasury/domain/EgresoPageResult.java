package com.jafethsoft.treasury.domain;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.math.BigDecimal;
import java.util.List;

/**
 * Resultado paginado inmutable de consulta de egresos de Caja Menor junto con el acumulado
 * monetario de los registros {@code ACTIVO} que coinciden con el filtro aplicado.
 */
public record EgresoPageResult(
        List<Egreso> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        BigDecimal totalValorActivo) {

    public EgresoPageResult {
        if (content == null) {
            throw new ValidationDomainException("content", "La lista de egresos no puede ser nula.");
        }
        content = List.copyOf(content);
        if (page < 0) {
            throw new ValidationDomainException("page", "El numero de pagina no puede ser negativo.");
        }
        if (size < 1) {
            throw new ValidationDomainException("size", "El tamano de pagina debe ser mayor o igual a 1.");
        }
        if (totalElements < 0L) {
            throw new ValidationDomainException("totalElements", "El total de elementos no puede ser negativo.");
        }
        if (totalPages < 0) {
            throw new ValidationDomainException("totalPages", "El total de paginas no puede ser negativo.");
        }
        if (totalValorActivo == null || totalValorActivo.scale() != 2 || totalValorActivo.signum() < 0) {
            throw new ValidationDomainException(
                    "totalValorActivo",
                    "El total de valor activo debe ser no negativo con escala exactamente 2.");
        }
    }
}
