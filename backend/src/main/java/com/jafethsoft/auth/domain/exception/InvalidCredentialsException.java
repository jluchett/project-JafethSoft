package com.jafethsoft.auth.domain.exception;

import com.jafethsoft.shared.domain.exception.DomainException;

/**
 * Excepcion de dominio ante credenciales invalidas, cuenta inactiva o bloqueada (mapeado a HTTP 401).
 */
public class InvalidCredentialsException extends DomainException {

    public static final String ERROR_TYPE = "authentication-failed";

    public InvalidCredentialsException() {
        this("Credenciales inválidas.");
    }

    public InvalidCredentialsException(String message) {
        super(ERROR_TYPE, message);
    }
}
