package com.jafethsoft.auth.domain.exception;

import com.jafethsoft.shared.domain.exception.DomainException;

/**
 * Excepcion de dominio cuando una direccion IP supera el limite de intentos permitidos (mapeado a HTTP 429).
 */
public class RateLimitExceededException extends DomainException {

    public static final String ERROR_TYPE = "rate-limit-exceeded";

    private final long retryAfterSeconds;

    public RateLimitExceededException(long retryAfterSeconds) {
        this("Demasiados intentos de autenticación. Intente nuevamente más tarde.", retryAfterSeconds);
    }

    public RateLimitExceededException(String message, long retryAfterSeconds) {
        super(ERROR_TYPE, message);
        if (retryAfterSeconds < 0) {
            throw new IllegalArgumentException("retryAfterSeconds no puede ser negativo");
        }
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
