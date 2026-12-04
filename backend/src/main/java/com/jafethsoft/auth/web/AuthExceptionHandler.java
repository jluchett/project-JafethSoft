package com.jafethsoft.auth.web;

import com.jafethsoft.auth.domain.exception.InvalidCredentialsException;
import com.jafethsoft.auth.domain.exception.RateLimitExceededException;
import com.jafethsoft.shared.web.ProblemDetailFactory;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Objects;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Manejador de excepciones especificas del modulo {@code auth} en formato RFC 9457
 * ({@code application/problem+json}) con prioridad superior a {@code GlobalExceptionHandler}.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AuthExceptionHandler {

    private final ProblemDetailFactory problemDetailFactory;

    public AuthExceptionHandler(ProblemDetailFactory problemDetailFactory) {
        this.problemDetailFactory = Objects.requireNonNull(
                problemDetailFactory, "problemDetailFactory no puede ser nulo");
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ProblemDetail> handleInvalidCredentials(
            InvalidCredentialsException ex,
            HttpServletRequest request) {
        ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.UNAUTHORIZED,
                ex.getErrorType(),
                "Error de autenticación",
                ex.getMessage(),
                request);
        return problemDetailFactory.toResponse(HttpStatus.UNAUTHORIZED, problem);
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ProblemDetail> handleRateLimitExceeded(
            RateLimitExceededException ex,
            HttpServletRequest request) {
        ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.TOO_MANY_REQUESTS,
                ex.getErrorType(),
                "Demasiados intentos",
                ex.getMessage(),
                request);
        return ResponseEntity
                .status(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
                .body(problem);
    }
}
