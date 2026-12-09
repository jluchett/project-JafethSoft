package com.jafethsoft.reporting.domain;

/**
 * Excepcion controlada lanzada cuando falla la compilacion, llenado o exportacion de un reporte PDF.
 */
public class ReportGenerationException extends RuntimeException {

    public ReportGenerationException(String message, Throwable cause) {
        super(message, cause);
    }

    public ReportGenerationException(String message) {
        super(message);
    }
}
