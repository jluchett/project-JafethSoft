package com.jafethsoft.treasury.web.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Solicitud HTTP para crear un nuevo egreso de Caja Menor ({@code POST /api/v1/egresos}, DEC-IMPL-17).
 */
public record CrearEgresoRequest(
        @NotBlank(message = "El nombre del beneficiario es obligatorio.")
        @Size(max = 255, message = "El nombre del beneficiario no puede superar 255 caracteres.")
        @Pattern(
                regexp = "^[^\\u0000-\\u001F\\u007F-\\u009F]*$",
                message = "El nombre del beneficiario no puede contener caracteres de control.")
        String nombre,
        @NotNull(message = "El valor del egreso es obligatorio.")
        @DecimalMin(value = "1000.00", message = "El valor mínimo permitido para un egreso de Caja Menor es $1.000 COP.")
        @DecimalMax(value = "999999999999.00", message = "El valor del egreso no puede superar 999999999999.00 COP.")
        @Digits(integer = 12, fraction = 2, message = "El valor del egreso admite máximo 12 dígitos enteros y 2 decimales.")
        BigDecimal valor,
        @NotBlank(message = "El concepto del egreso es obligatorio.")
        @Size(max = 255, message = "El concepto del egreso no puede superar 255 caracteres.")
        @Pattern(
                regexp = "^[^\\u0000-\\u001F\\u007F-\\u009F]*$",
                message = "El concepto del egreso no puede contener caracteres de control.")
        String concepto,
        @Positive(message = "El número provisional mostrado debe ser mayor que cero.")
        Long numeroProvisionalMostrado) {
}
