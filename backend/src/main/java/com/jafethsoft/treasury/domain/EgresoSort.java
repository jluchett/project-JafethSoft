package com.jafethsoft.treasury.domain;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;

/**
 * Catalogo cerrado (whitelist) de criterios de ordenamiento permitidos en el listado de egresos
 * de Caja Menor (DEC-IMPL-17). Impide la inyeccion SQL en clausulas {@code ORDER BY}.
 */
public enum EgresoSort {

    NUMERO_DESC("numero,desc"),
    NUMERO_ASC("numero,asc"),
    FECHA_DESC("fecha,desc"),
    FECHA_ASC("fecha,asc"),
    VALOR_DESC("valor,desc"),
    VALOR_ASC("valor,asc");

    private final String paramValue;

    EgresoSort(String paramValue) {
        this.paramValue = paramValue;
    }

    public String getParamValue() {
        return paramValue;
    }

    public static EgresoSort fromParam(String raw) {
        if (raw == null || raw.isBlank()) {
            return NUMERO_DESC;
        }
        String normalized = raw.strip();
        for (EgresoSort candidate : values()) {
            if (candidate.paramValue.equals(normalized)) {
                return candidate;
            }
        }
        throw new ValidationDomainException(
                "sort",
                "Criterio de ordenamiento invalido. Valores permitidos: "
                        + "numero,desc; numero,asc; fecha,desc; fecha,asc; valor,desc; valor,asc.");
    }
}
