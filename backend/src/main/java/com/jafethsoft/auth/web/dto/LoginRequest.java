package com.jafethsoft.auth.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload de entrada para {@code POST /api/v1/auth/login}.
 * Enmascara {@code password} en {@link #toString()} para evitar fugas en logs.
 */
public record LoginRequest(
        @NotBlank(message = "El código de usuario es obligatorio.")
        @Size(max = 20, message = "El código de usuario no puede superar 20 caracteres.")
        String codigo,

        @NotBlank(message = "La contraseña es obligatoria.")
        @Size(max = 128, message = "La contraseña no puede superar 128 caracteres.")
        String password) {

    @Override
    public String toString() {
        return "LoginRequest[codigo=" + codigo + ", password=****]";
    }
}
