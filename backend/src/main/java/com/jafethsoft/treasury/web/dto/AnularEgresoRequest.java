package com.jafethsoft.treasury.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Solicitud HTTP para la anulacion auditada de un egreso ({@code POST /api/v1/egresos/{numero}/anular}, DEC-IMPL-17).
 */
public record AnularEgresoRequest(
        @NotBlank(message = "El motivo de anulación es obligatorio.")
        @Size(min = 5, max = 500, message = "El motivo de anulación debe tener entre 5 y 500 caracteres.")
        @Pattern(
                regexp = "^[^\\u0000-\\u001F\\u007F-\\u009F]*$",
                message = "El motivo de anulación no puede contener caracteres de control.")
        String motivo) {
}
