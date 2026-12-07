package com.jafethsoft.treasury.domain;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;

/**
 * Datos validados para registrar un nuevo egreso de Caja Menor en {@code caja_menor} (DEC-IMPL-17, ADR-008).
 */
public record NuevoEgresoData(
        long numero,
        String nombre,
        BigDecimal valor,
        String concepto,
        OffsetDateTime fecha,
        String letras,
        long createdBy,
        OffsetDateTime createdAt) {

    public static final BigDecimal MIN_VALOR = new BigDecimal("1000.00");
    public static final BigDecimal MAX_VALOR = new BigDecimal("999999999999.00");
    public static final int MAX_TEXT_LENGTH = 255;

    public NuevoEgresoData {
        if (numero <= 0L) {
            throw new ValidationDomainException("numero", "El numero de egreso debe ser mayor que cero.");
        }
        nombre = validateAndNormalizeText("nombre", nombre);
        valor = validateAndNormalizeValor(valor);
        concepto = validateAndNormalizeText("concepto", concepto);
        if (fecha == null) {
            throw new ValidationDomainException("fecha", "La fecha del egreso es obligatoria.");
        }
        letras = validateAndNormalizeText("letras", letras);
        if (createdBy <= 0L) {
            throw new ValidationDomainException("createdBy", "El usuario creador debe ser mayor que cero.");
        }
        if (createdAt == null) {
            throw new ValidationDomainException("createdAt", "La fecha de creacion es obligatoria.");
        }
    }

    private static BigDecimal validateAndNormalizeValor(BigDecimal rawValor) {
        if (rawValor == null) {
            throw new ValidationDomainException("valor", "El valor del egreso es obligatorio.");
        }
        if (rawValor.scale() > 2) {
            throw new ValidationDomainException("valor", "El valor del egreso admite maximo 2 decimales.");
        }
        if (rawValor.compareTo(MIN_VALOR) < 0) {
            throw new ValidationDomainException("valor", "El valor del egreso debe ser mayor o igual a 1000.00 COP.");
        }
        if (rawValor.compareTo(MAX_VALOR) > 0) {
            throw new ValidationDomainException(
                    "valor",
                    "El valor del egreso no puede superar 999999999999.00 COP.");
        }
        return rawValor.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static String validateAndNormalizeText(String field, String raw) {
        if (raw == null) {
            throw new ValidationDomainException(field, "El campo " + field + " es obligatorio.");
        }
        if (raw.codePoints().anyMatch(Character::isISOControl)) {
            throw new ValidationDomainException(
                    field,
                    "El campo " + field + " no puede contener caracteres de control.");
        }
        String stripped = raw.strip();
        if (stripped.isEmpty()) {
            throw new ValidationDomainException(field, "El campo " + field + " no puede estar vacio.");
        }
        if (stripped.length() > MAX_TEXT_LENGTH) {
            throw new ValidationDomainException(
                    field,
                    "El campo " + field + " no puede superar " + MAX_TEXT_LENGTH + " caracteres.");
        }
        return stripped;
    }
}
