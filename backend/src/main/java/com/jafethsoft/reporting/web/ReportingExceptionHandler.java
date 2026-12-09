package com.jafethsoft.reporting.web;

import com.jafethsoft.reporting.domain.ReportGenerationException;
import com.jafethsoft.shared.web.ProblemDetailFactory;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Manejador de excepciones especificas del modulo {@code reporting} en formato RFC 9457
 * ({@code application/problem+json}) sin exponer stack traces ni detalles internos de JasperReports.
 */
@RestControllerAdvice(assignableTypes = ReciboEgresoPdfController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ReportingExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ReportingExceptionHandler.class);

    private final ProblemDetailFactory problemDetailFactory;

    public ReportingExceptionHandler(ProblemDetailFactory problemDetailFactory) {
        this.problemDetailFactory = Objects.requireNonNull(
                problemDetailFactory, "problemDetailFactory no puede ser nulo");
    }

    @ExceptionHandler(ReportGenerationException.class)
    public ResponseEntity<ProblemDetail> handleReportGenerationException(
            ReportGenerationException ex,
            HttpServletRequest request) {
        String correlationId = problemDetailFactory.resolveCorrelationId(request);
        log.error("Error controlado generando reporte PDF [correlationId={}]", correlationId, ex);

        ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "internal-server-error",
                "Error al generar documento PDF",
                "No fue posible generar el documento PDF solicitado. Intente nuevamente.",
                request,
                null,
                correlationId);

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .cacheControl(CacheControl.noStore())
                .body(problem);
    }
}
