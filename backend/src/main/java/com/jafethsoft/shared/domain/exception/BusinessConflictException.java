package com.jafethsoft.shared.domain.exception;

/**
 * Excepcion de dominio ante conflictos de estado o duplicidad de negocio (mapeado a HTTP 409).
 */
public class BusinessConflictException extends DomainException {

    public static final String ERROR_TYPE = "business-conflict";

    public BusinessConflictException(String message) {
        super(ERROR_TYPE, message);
    }
}
