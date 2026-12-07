package com.jafethsoft.treasury.domain;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.time.OffsetDateTime;

/**
 * Metadatos inmutables de auditoria de anulacion de un egreso de Caja Menor (ADR-003).
 */
public record AnulacionInfo(
        UsuarioResumen anuladoPor,
        OffsetDateTime anuladoEn,
        String motivo) {

    public static final int MIN_MOTIVO_LENGTH = 5;
    public static final int MAX_MOTIVO_LENGTH = 500;

    public AnulacionInfo {
        if (anuladoPor == null) {
            throw new ValidationDomainException("anuladoPor", "El usuario que anula el egreso es obligatorio.");
        }
        if (anuladoEn == null) {
            throw new ValidationDomainException("anuladoEn", "La fecha y hora de anulacion es obligatoria.");
        }
        motivo = validateAndNormalizeMotivo(motivo);
    }

    public static String validateAndNormalizeMotivo(String rawMotivo) {
        return validateAndNormalizeMotivo("motivo", rawMotivo);
    }

    public static String validateAndNormalizeMotivo(String fieldName, String rawMotivo) {
        if (rawMotivo == null) {
            throw new ValidationDomainException(fieldName, "El motivo de anulacion es obligatorio.");
        }
        if (rawMotivo.codePoints().anyMatch(Character::isISOControl)) {
            throw new ValidationDomainException(
                    fieldName,
                    "El motivo de anulacion no puede contener caracteres de control.");
        }
        String stripped = rawMotivo.strip();
        if (stripped.length() < MIN_MOTIVO_LENGTH) {
            throw new ValidationDomainException(
                    fieldName,
                    "El motivo de anulacion debe tener al menos " + MIN_MOTIVO_LENGTH + " caracteres.");
        }
        if (stripped.length() > MAX_MOTIVO_LENGTH) {
            throw new ValidationDomainException(
                    fieldName,
                    "El motivo de anulacion no puede superar " + MAX_MOTIVO_LENGTH + " caracteres.");
        }
        return stripped;
    }
}
