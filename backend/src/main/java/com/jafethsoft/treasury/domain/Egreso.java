package com.jafethsoft.treasury.domain;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Representacion inmutable de dominio de un egreso de Caja Menor (ADR-003, ADR-008).
 * Disenada para ser consumida por la capa de aplicacion y por el modulo {@code reporting} (E5)
 * sin exponer entidades JPA.
 */
public record Egreso(
        Long id,
        Long numero,
        String nombre,
        BigDecimal valor,
        String concepto,
        OffsetDateTime fecha,
        String letras,
        EstadoEgreso estado,
        UsuarioResumen creadoPor,
        OffsetDateTime creadoEn,
        AnulacionInfo anulacion) {

    public static final BigDecimal MIN_VALOR = NuevoEgresoData.MIN_VALOR;

    public Egreso {
        if (id == null || id <= 0L) {
            throw new ValidationDomainException("id", "El identificador del egreso debe ser mayor que cero.");
        }
        if (numero == null || numero <= 0L) {
            throw new ValidationDomainException("numero", "El numero del egreso debe ser mayor que cero.");
        }
        if (nombre == null || nombre.isBlank()) {
            throw new ValidationDomainException("nombre", "El nombre del beneficiario no puede ser nulo ni vacio.");
        }
        if (valor == null || valor.scale() != 2 || valor.compareTo(MIN_VALOR) < 0) {
            throw new ValidationDomainException(
                    "valor",
                    "El valor del egreso debe tener escala exacta 2 y ser mayor o igual a 1000.00 COP.");
        }
        if (concepto == null || concepto.isBlank()) {
            throw new ValidationDomainException("concepto", "El concepto del egreso no puede ser nulo ni vacio.");
        }
        if (fecha == null) {
            throw new ValidationDomainException("fecha", "La fecha del egreso es obligatoria.");
        }
        if (letras == null || letras.isBlank()) {
            throw new ValidationDomainException("letras", "El valor en letras no puede ser nulo ni vacio.");
        }
        if (estado == null) {
            throw new ValidationDomainException("estado", "El estado del egreso es obligatorio.");
        }
        if (creadoPor == null) {
            throw new ValidationDomainException("creadoPor", "El usuario creador del egreso es obligatorio.");
        }
        if (creadoEn == null) {
            throw new ValidationDomainException("creadoEn", "La fecha de creacion del egreso es obligatoria.");
        }
        if (estado == EstadoEgreso.ACTIVO && anulacion != null) {
            throw new ValidationDomainException(
                    "anulacion",
                    "Un egreso en estado ACTIVO no puede tener informacion de anulacion.");
        }
        if (estado == EstadoEgreso.ANULADO) {
            if (anulacion == null) {
                throw new ValidationDomainException(
                        "anulacion",
                        "Un egreso en estado ANULADO requiere informacion de anulacion.");
            }
            if (anulacion.anuladoEn().isBefore(creadoEn)) {
                throw new ValidationDomainException(
                        "anuladoEn",
                        "La fecha de anulacion no puede ser anterior a la fecha de creacion.");
            }
        }
        nombre = nombre.strip();
        concepto = concepto.strip();
        letras = letras.strip();
    }
}
