package com.jafethsoft.shared.web;

import com.jafethsoft.shared.domain.exception.BusinessConflictException;
import com.jafethsoft.shared.domain.exception.ResourceNotFoundException;
import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Manejador global de excepciones HTTP conforme a RFC 9457 ({@code application/problem+json})
 * y al contrato OpenAPI de JafethSoft Web. Nunca expone stack traces, nombres de clases
 * internas ni sentencias SQL en respuestas al cliente.
 *
 * <p>Relanza explicitamente {@link AuthenticationException} y {@link AccessDeniedException}
 * para que {@code ExceptionTranslationFilter} de Spring Security las enrute a los manejadores
 * RFC 9457 de {@code 401}/{@code 403} y jamas caigan en el fallback generico {@code 500}.</p>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    public static final String PROBLEM_BASE_URI = ProblemDetailFactory.PROBLEM_BASE_URI;

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final ProblemDetailFactory problemDetailFactory;

    @Autowired
    public GlobalExceptionHandler(ObjectProvider<ProblemDetailFactory> problemDetailFactoryProvider, Clock clock) {
        Objects.requireNonNull(problemDetailFactoryProvider, "problemDetailFactoryProvider no puede ser nulo");
        Objects.requireNonNull(clock, "clock no puede ser nulo");
        this.problemDetailFactory = problemDetailFactoryProvider.getIfAvailable(() -> new ProblemDetailFactory(clock));
    }

    public GlobalExceptionHandler(ProblemDetailFactory problemDetailFactory) {
        this.problemDetailFactory = Objects.requireNonNull(
                problemDetailFactory, "problemDetailFactory no puede ser nulo");
    }

    public GlobalExceptionHandler(Clock clock) {
        this(new ProblemDetailFactory(clock));
    }

    @ExceptionHandler(AuthenticationException.class)
    public void rethrowAuthenticationException(AuthenticationException ex) {
        throw ex;
    }

    @ExceptionHandler(AccessDeniedException.class)
    public void rethrowAccessDeniedException(AccessDeniedException ex) {
        throw ex;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpServletRequest request) {

        List<ProblemErrorItem> errors = new ArrayList<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            String message = fieldError.getDefaultMessage() != null
                    ? fieldError.getDefaultMessage()
                    : "Valor inválido.";
            errors.add(new ProblemErrorItem(fieldError.getField(), message));
        }
        for (ObjectError globalError : ex.getBindingResult().getGlobalErrors()) {
            String message = globalError.getDefaultMessage() != null
                    ? globalError.getDefaultMessage()
                    : "Regla de validación incumplida.";
            errors.add(new ProblemErrorItem(globalError.getObjectName(), message));
        }

        ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.BAD_REQUEST,
                "validation-error",
                "Error de validación",
                "Uno o más campos no cumplen las reglas de validación.",
                request,
                errors);
        return problemDetailFactory.toResponse(HttpStatus.BAD_REQUEST, problem);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(
            ConstraintViolationException ex,
            HttpServletRequest request) {

        List<ProblemErrorItem> errors = ex.getConstraintViolations().stream()
                .map(violation -> new ProblemErrorItem(
                        extractLeafPropertyName(violation),
                        violation.getMessage() != null ? violation.getMessage() : "Valor inválido."))
                .toList();

        ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.BAD_REQUEST,
                "validation-error",
                "Error de validación",
                "Uno o más parámetros no cumplen las reglas de validación.",
                request,
                errors);
        return problemDetailFactory.toResponse(HttpStatus.BAD_REQUEST, problem);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ProblemDetail> handleHandlerMethodValidation(
            HandlerMethodValidationException ex,
            HttpServletRequest request) {

        List<ProblemErrorItem> errors = new ArrayList<>();
        ex.getParameterValidationResults().forEach(result -> {
            String paramName = result.getMethodParameter().getParameterName();
            String field = (paramName != null && !paramName.isBlank()) ? paramName : "parametro";
            result.getResolvableErrors().forEach(resolvable -> {
                String message = resolvable.getDefaultMessage() != null
                        ? resolvable.getDefaultMessage()
                        : "Valor inválido.";
                errors.add(new ProblemErrorItem(field, message));
            });
        });

        ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.BAD_REQUEST,
                "validation-error",
                "Error de validación",
                "Uno o más parámetros no cumplen las reglas de validación.",
                request,
                errors);
        return problemDetailFactory.toResponse(HttpStatus.BAD_REQUEST, problem);
    }

    @ExceptionHandler(ValidationDomainException.class)
    public ResponseEntity<ProblemDetail> handleValidationDomain(
            ValidationDomainException ex,
            HttpServletRequest request) {

        String field = (ex.getField() != null && !ex.getField().isBlank()) ? ex.getField() : "general";
        List<ProblemErrorItem> errors = List.of(new ProblemErrorItem(field, ex.getMessage()));

        ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.BAD_REQUEST,
                ex.getErrorType(),
                "Error de validación",
                ex.getMessage(),
                request,
                errors);
        return problemDetailFactory.toResponse(HttpStatus.BAD_REQUEST, problem);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleResourceNotFound(
            ResourceNotFoundException ex,
            HttpServletRequest request) {

        ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.NOT_FOUND,
                ex.getErrorType(),
                "Recurso no encontrado",
                ex.getMessage(),
                request);
        return problemDetailFactory.toResponse(HttpStatus.NOT_FOUND, problem);
    }

    @ExceptionHandler(BusinessConflictException.class)
    public ResponseEntity<ProblemDetail> handleBusinessConflict(
            BusinessConflictException ex,
            HttpServletRequest request) {

        ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.CONFLICT,
                ex.getErrorType(),
                "Conflicto de negocio",
                ex.getMessage(),
                request);
        return problemDetailFactory.toResponse(HttpStatus.CONFLICT, problem);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException ex,
            HttpServletRequest request) {

        ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.METHOD_NOT_ALLOWED,
                "method-not-allowed",
                "Método HTTP no permitido",
                "El método HTTP solicitado no está permitido para este recurso.",
                request);

        ResponseEntity.BodyBuilder builder = ResponseEntity
                .status(HttpStatus.METHOD_NOT_ALLOWED)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON);

        Set<HttpMethod> supportedMethods = ex.getSupportedHttpMethods();
        if (supportedMethods != null && !supportedMethods.isEmpty()) {
            builder.allow(supportedMethods.toArray(HttpMethod[]::new));
        }
        return builder.body(problem);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex,
            HttpServletRequest request) {

        ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.BAD_REQUEST,
                "malformed-request",
                "Solicitud mal formada",
                "El cuerpo de la solicitud JSON no es válido o contiene valores incompatibles.",
                request);
        return problemDetailFactory.toResponse(HttpStatus.BAD_REQUEST, problem);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleMethodArgumentTypeMismatch(
            MethodArgumentTypeMismatchException ex,
            HttpServletRequest request) {

        String paramName = (ex.getName() != null && !ex.getName().isBlank()) ? ex.getName() : "parametro";
        List<ProblemErrorItem> errors = List.of(
                new ProblemErrorItem(paramName, "Formato inválido para el parámetro."));

        ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.BAD_REQUEST,
                "validation-error",
                "Error de validación",
                "El parámetro '" + paramName + "' tiene un formato inválido.",
                request,
                errors);
        return problemDetailFactory.toResponse(HttpStatus.BAD_REQUEST, problem);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleGenericException(
            Exception ex,
            HttpServletRequest request) {

        String correlationId = problemDetailFactory.resolveCorrelationId(request);
        if (request != null && request.getAttribute(CorrelationIdFilter.CORRELATION_ID_MDC_KEY) == null) {
            request.setAttribute(CorrelationIdFilter.CORRELATION_ID_MDC_KEY, correlationId);
        }
        log.error("Error interno no controlado [correlationId={}]", correlationId, ex);

        ProblemDetail problem = problemDetailFactory.create(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "internal-server-error",
                "Error interno del servidor",
                "Ocurrió un error inesperado al procesar la solicitud.",
                request,
                null,
                correlationId);
        return problemDetailFactory.toResponse(HttpStatus.INTERNAL_SERVER_ERROR, problem);
    }

    private String extractLeafPropertyName(ConstraintViolation<?> violation) {
        String lastNode = "parametro";
        Path propertyPath = violation.getPropertyPath();
        if (propertyPath != null) {
            for (Path.Node node : propertyPath) {
                if (node.getName() != null && !node.getName().isBlank()) {
                    lastNode = node.getName();
                }
            }
        }
        return lastNode;
    }
}
