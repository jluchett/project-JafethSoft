package com.jafethsoft.shared.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Filtro HTTP que propaga o genera un identificador de correlacion sanitizado contra
 * log injection (CRLF y caracteres de control), lo expone en MDC y en la cabecera
 * de respuesta X-Correlation-Id, y garantiza su limpieza en bloque finally.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String CORRELATION_ID_HEADER = "X-Correlation-Id";
    public static final String CORRELATION_ID_MDC_KEY = "correlationId";
    public static final int MAX_CORRELATION_ID_LENGTH = 64;

    private static final Pattern DISALLOWED_CHARS = Pattern.compile("[^a-zA-Z0-9._-]");

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String correlationId = sanitizeOrGenerate(request.getHeader(CORRELATION_ID_HEADER));
        MDC.put(CORRELATION_ID_MDC_KEY, correlationId);
        request.setAttribute(CORRELATION_ID_MDC_KEY, correlationId);
        response.setHeader(CORRELATION_ID_HEADER, correlationId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(CORRELATION_ID_MDC_KEY);
        }
    }

    /**
     * Sanitiza un valor de X-Correlation-Id eliminando cualquier caracter fuera de
     * [a-zA-Z0-9._-] (incluyendo \r, \n y caracteres de control/no imprimibles) y
     * truncandolo a un maximo de 64 caracteres. Si el resultado queda vacio, genera un UUID.
     */
    public static String sanitizeOrGenerate(String rawHeader) {
        if (rawHeader == null || rawHeader.isEmpty()) {
            return UUID.randomUUID().toString();
        }
        String sanitized = DISALLOWED_CHARS.matcher(rawHeader).replaceAll("");
        if (sanitized.isEmpty()) {
            return UUID.randomUUID().toString();
        }
        if (sanitized.length() > MAX_CORRELATION_ID_LENGTH) {
            return sanitized.substring(0, MAX_CORRELATION_ID_LENGTH);
        }
        return sanitized;
    }
}
