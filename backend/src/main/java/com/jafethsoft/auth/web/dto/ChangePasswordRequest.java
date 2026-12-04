package com.jafethsoft.auth.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload de entrada para {@code POST /api/v1/auth/change-password} (DEC-IMPL-14: 12..128 caracteres).
 * Enmascara ambas contraseñas en {@link #toString()}.
 */
public record ChangePasswordRequest(
        @NotBlank(message = "La contraseña actual es obligatoria.")
        @Size(max = 128, message = "La contraseña actual no puede superar 128 caracteres.")
        String currentPassword,

        @NotBlank(message = "La nueva contraseña es obligatoria.")
        @Size(min = 12, max = 128, message = "La nueva contraseña debe tener entre 12 y 128 caracteres.")
        String newPassword) {

    @Override
    public String toString() {
        return "ChangePasswordRequest[currentPassword=****, newPassword=****]";
    }
}
