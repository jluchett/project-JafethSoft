package com.jafethsoft.reporting.domain;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.util.Arrays;

/**
 * Resultado inmutable de la generacion de un documento PDF.
 */
public record PdfDocumentResult(
        byte[] content,
        String filename,
        long numero,
        boolean anulado) {

    public PdfDocumentResult {
        if (content == null || content.length == 0) {
            throw new ValidationDomainException("content", "El contenido PDF generado no puede estar vacío.");
        }
        if (filename == null || filename.isBlank()) {
            throw new ValidationDomainException("filename", "El nombre de archivo PDF es obligatorio.");
        }
        if (numero <= 0L) {
            throw new ValidationDomainException("numero", "El número del documento debe ser mayor que cero.");
        }
        content = Arrays.copyOf(content, content.length);
        filename = filename.strip();
    }

    @Override
    public byte[] content() {
        return Arrays.copyOf(content, content.length);
    }
}
