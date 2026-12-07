package com.jafethsoft.treasury.domain;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;

/**
 * Proyeccion minima inmutable de un usuario asociado a la auditoria de un egreso
 * sin acoplar el modulo {@code treasury} al modulo {@code auth} (ADR-001).
 */
public record UsuarioResumen(
        Long id,
        String codigo,
        String nombre) {

    public UsuarioResumen {
        if (id == null || id <= 0L) {
            throw new ValidationDomainException("id", "El identificador del usuario debe ser mayor que cero.");
        }
        if (codigo == null || codigo.isBlank()) {
            throw new ValidationDomainException("codigo", "El codigo del usuario no puede ser nulo ni vacio.");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new ValidationDomainException("nombre", "El nombre del usuario no puede ser nulo ni vacio.");
        }
        codigo = codigo.strip();
        nombre = nombre.strip();
    }
}
