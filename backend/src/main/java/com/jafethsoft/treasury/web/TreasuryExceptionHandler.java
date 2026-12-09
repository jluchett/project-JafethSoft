package com.jafethsoft.treasury.web;

import com.jafethsoft.shared.domain.exception.BusinessConflictException;
import com.jafethsoft.shared.web.ProblemDetailFactory;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Manejador de excepciones especificas de {@link EgresoController} en formato RFC 9457
 * ({@code application/problem+json}) con prioridad superior a {@code GlobalExceptionHandler}.
 * Traduce conflictos de bloqueo pesimista ({@code SQLSTATE 55P03}, {@code lock_timeout = '5s'})
 * a {@code 409 Conflict} sin exponer SQL ni stack traces.
 */
@RestControllerAdvice(assignableTypes = EgresoController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TreasuryExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(TreasuryExceptionHandler.class);

    private final ProblemDetailFactory problemDetailFactory;

    public TreasuryExceptionHandler(ProblemDetailFactory problemDetailFactory) {
        this.problemDetailFactory = Objects.requireNonNull(
                problemDetailFactory, "problemDetailFactory no puede ser nulo");
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<ProblemDetail> handlePessimisticLockingFailure(
            PessimisticLockingFailureException ex,
            HttpServletRequest request) {
        String correlationId = problemDetailFactory.resolveCorrelationId(request);
        log.warn("Conflicto de bloqueo concurrente en modulo treasury [correlationId={}]", correlationId);

        ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.CONFLICT,
                BusinessConflictException.ERROR_TYPE,
                "Conflicto de concurrencia",
                "El egreso está siendo procesado por otra operación concurrente. Intente nuevamente.",
                request,
                null,
                correlationId);

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .cacheControl(CacheControl.noStore())
                .body(problem);
    }
}
