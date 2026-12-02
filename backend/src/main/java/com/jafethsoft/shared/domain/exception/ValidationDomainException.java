package com.jafethsoft.shared.domain.exception;

/**
 * Excepcion de dominio ante incumplimiento de reglas de validacion de negocio (mapeado a HTTP 400).
 */
public class ValidationDomainException extends DomainException {

    public static final String ERROR_TYPE = "validation-error";

    private final String field;

    public ValidationDomainException(String message) {
        this(null, message);
    }

    public ValidationDomainException(String field, String message) {
        super(ERROR_TYPE, message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
