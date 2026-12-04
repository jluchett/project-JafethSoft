package com.jafethsoft.shared.web;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/**
 * Fabrica transversal de respuestas de error RFC 9457 ({@code application/problem+json})
 * con zona horaria {@code America/Bogota} (-05:00) y propagacion uniforme de {@code correlationId}.
 */
@Component
public class ProblemDetailFactory {

    public static final String PROBLEM_BASE_URI = "https://jafethsoft.local/problems/";

    private final Clock clock;

    public ProblemDetailFactory(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock no puede ser nulo");
    }

    public ProblemDetail create(
            HttpStatus status,
            String errorSlug,
            String title,
            String detail,
            HttpServletRequest request) {
        return create(status, errorSlug, title, detail, request, null, resolveCorrelationId(request));
    }

    public ProblemDetail create(
            HttpStatus status,
            String errorSlug,
            String title,
            String detail,
            HttpServletRequest request,
            List<ProblemErrorItem> errors) {
        return create(status, errorSlug, title, detail, request, errors, resolveCorrelationId(request));
    }

    public ProblemDetail create(
            HttpStatus status,
            String errorSlug,
            String title,
            String detail,
            HttpServletRequest request,
            List<ProblemErrorItem> errors,
            String correlationId) {

        Objects.requireNonNull(status, "status no puede ser nulo");
        Objects.requireNonNull(errorSlug, "errorSlug no puede ser nulo");
        String resolvedCorrelationId = (correlationId != null && !correlationId.isBlank())
                ? correlationId
                : resolveCorrelationId(request);

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(PROBLEM_BASE_URI + errorSlug));
        problem.setTitle(title);
        problem.setInstance(resolveInstanceUri(request));

        String timestamp = OffsetDateTime.now(clock)
                .truncatedTo(ChronoUnit.SECONDS)
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        problem.setProperty("timestamp", timestamp);
        problem.setProperty("correlationId", resolvedCorrelationId);

        if (errors != null && !errors.isEmpty()) {
            problem.setProperty("errors", errors);
        }
        return problem;
    }

    public ResponseEntity<ProblemDetail> toResponse(HttpStatus status, ProblemDetail problem) {
        return ResponseEntity
                .status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }

    public String resolveCorrelationId(HttpServletRequest request) {
        String fromMdc = MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
        if (fromMdc != null && !fromMdc.isBlank()) {
            return fromMdc;
        }
        if (request != null) {
            Object fromAttr = request.getAttribute(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
            if (fromAttr instanceof String attrValue && !attrValue.isBlank()) {
                return attrValue;
            }
            String headerValue = request.getHeader(CorrelationIdFilter.CORRELATION_ID_HEADER);
            if (headerValue != null && !headerValue.isBlank()) {
                String sanitized = CorrelationIdFilter.sanitizeOrGenerate(headerValue);
                request.setAttribute(CorrelationIdFilter.CORRELATION_ID_MDC_KEY, sanitized);
                return sanitized;
            }
        }
        String generated = UUID.randomUUID().toString();
        if (request != null) {
            request.setAttribute(CorrelationIdFilter.CORRELATION_ID_MDC_KEY, generated);
        }
        return generated;
    }

    private URI resolveInstanceUri(HttpServletRequest request) {
        String requestUri = request != null ? request.getRequestURI() : "/";
        try {
            return URI.create(requestUri != null && !requestUri.isBlank() ? requestUri : "/");
        } catch (IllegalArgumentException ex) {
            return URI.create("/");
        }
    }
}
