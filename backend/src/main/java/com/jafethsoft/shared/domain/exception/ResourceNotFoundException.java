package com.jafethsoft.shared.domain.exception;

/**
 * Excepcion de dominio cuando el recurso solicitado no existe (mapeado a HTTP 404).
 */
public class ResourceNotFoundException extends DomainException {

    public static final String ERROR_TYPE = "resource-not-found";

    public ResourceNotFoundException(String message) {
        super(ERROR_TYPE, message);
    }
}
