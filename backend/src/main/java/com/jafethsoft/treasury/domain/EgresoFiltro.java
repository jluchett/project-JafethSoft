package com.jafethsoft.treasury.domain;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.time.LocalDate;

/**
 * Criterios validados de filtrado, paginacion y ordenamiento para consultar egresos de Caja Menor
 * (DEC-IMPL-17, ADR-008).
 */
public record EgresoFiltro(
        Long numero,
        String nombre,
        EstadoEgreso estado,
        LocalDate fechaDesde,
        LocalDate fechaHasta,
        int page,
        int size,
        EgresoSort sort) {

    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;
    public static final int MIN_YEAR = 1900;
    public static final int MAX_YEAR = 9999;

    public EgresoFiltro {
        if (numero != null && numero <= 0L) {
            throw new ValidationDomainException("numero", "El numero de egreso debe ser mayor que cero.");
        }
        if (nombre != null) {
            if (nombre.codePoints().anyMatch(Character::isISOControl)) {
                throw new ValidationDomainException(
                        "nombre",
                        "El filtro de nombre no puede contener caracteres de control.");
            }
            String stripped = nombre.strip();
            if (stripped.length() > NuevoEgresoData.MAX_TEXT_LENGTH) {
                throw new ValidationDomainException(
                        "nombre",
                        "El filtro de nombre no puede superar " + NuevoEgresoData.MAX_TEXT_LENGTH + " caracteres.");
            }
            nombre = stripped.isEmpty() ? null : stripped;
        }
        if (fechaDesde != null && (fechaDesde.getYear() < MIN_YEAR || fechaDesde.getYear() > MAX_YEAR)) {
            throw new ValidationDomainException(
                    "fechaDesde",
                    "El ano de fechaDesde debe estar entre " + MIN_YEAR + " y " + MAX_YEAR + ".");
        }
        if (fechaHasta != null && (fechaHasta.getYear() < MIN_YEAR || fechaHasta.getYear() > MAX_YEAR)) {
            throw new ValidationDomainException(
                    "fechaHasta",
                    "El ano de fechaHasta debe estar entre " + MIN_YEAR + " y " + MAX_YEAR + ".");
        }
        if (fechaDesde != null && fechaHasta != null && fechaDesde.isAfter(fechaHasta)) {
            throw new ValidationDomainException(
                    "fechaDesde",
                    "La fecha inicial no puede ser posterior a la fecha final.");
        }
        if (page < 0) {
            throw new ValidationDomainException("page", "El numero de pagina no puede ser negativo.");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new ValidationDomainException(
                    "size",
                    "El tamano de pagina debe estar entre 1 y " + MAX_SIZE + ".");
        }
        if (sort == null) {
            throw new ValidationDomainException("sort", "El criterio de ordenamiento es obligatorio.");
        }
    }
}
