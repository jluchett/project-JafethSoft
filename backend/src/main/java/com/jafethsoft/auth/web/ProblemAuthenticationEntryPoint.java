package com.jafethsoft.auth.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * Punto de entrada de Spring Security que devuelve {@code 401 Unauthorized} en formato
 * RFC 9457 ({@code authentication-failed}) sin cabecera {@code WWW-Authenticate} ni redireccion.
 */
@Component
public class ProblemAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ProblemDetailResponseWriter responseWriter;

    public ProblemAuthenticationEntryPoint(ProblemDetailResponseWriter responseWriter) {
        this.responseWriter = Objects.requireNonNull(responseWriter, "responseWriter no puede ser nulo");
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException) throws IOException {
        responseWriter.write(
                request,
                response,
                HttpStatus.UNAUTHORIZED,
                "authentication-failed",
                "No autenticado",
                "Se requiere iniciar sesión para acceder a este recurso.");
    }
}
