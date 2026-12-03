package com.jafethsoft.shared.domain.exception;

import java.util.Objects;

/**
 * Excepcion base de dominio libre de dependencias HTTP o de transporte.
 */
public abstract class DomainException extends RuntimeException {

    private final String errorType;

    protected DomainException(String errorType, String message) {
        super(message);
        this.errorType = Objects.requireNonNull(errorType, "errorType no puede ser nulo");
    }

    protected DomainException(String errorType, String message, Throwable cause) {
        super(message, cause);
        this.errorType = Objects.requireNonNull(errorType, "errorType no puede ser nulo");
    }

    public String getErrorType() {
        return errorType;
    }
}
