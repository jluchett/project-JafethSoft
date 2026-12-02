package com.jafethsoft.shared.web;

/**
 * Elemento individual de error de validacion incluido en respuestas RFC 9457 (ProblemDetail).
 */
public record ProblemErrorItem(String field, String message) {
}
