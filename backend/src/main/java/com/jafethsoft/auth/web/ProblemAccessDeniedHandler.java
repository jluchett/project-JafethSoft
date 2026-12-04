package com.jafethsoft.auth.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * Manejador de acceso denegado de Spring Security ({@code @PreAuthorize} y fallos CSRF)
 * que responde {@code 403 Forbidden} en formato RFC 9457 ({@code access-denied}) con mensaje seguro.
 */
@Component
public class ProblemAccessDeniedHandler implements AccessDeniedHandler {

    private final ProblemDetailResponseWriter responseWriter;

    public ProblemAccessDeniedHandler(ProblemDetailResponseWriter responseWriter) {
        this.responseWriter = Objects.requireNonNull(responseWriter, "responseWriter no puede ser nulo");
    }

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException) throws IOException {
        responseWriter.write(
                request,
                response,
                HttpStatus.FORBIDDEN,
                "access-denied",
                "Acceso denegado",
                "No tiene permisos suficientes o falta validación de seguridad para esta operación.");
    }
}
