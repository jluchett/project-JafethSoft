package com.jafethsoft.reporting.web;

import com.jafethsoft.reporting.application.ReciboEgresoPdfService;
import com.jafethsoft.reporting.domain.PdfDocumentResult;
import com.jafethsoft.shared.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Objects;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Adaptador REST del modulo {@code reporting} para descarga/visualizacion del Recibo de Egreso en PDF
 * ({@code wave1-openapi-contract.md} §5.1, {@code test-plan.md} §1.5, {@code DEC-IMPL-18}).
 */
@RestController
@RequestMapping("/api/v1/egresos")
@Tag(
        name = "Reportes PDF",
        description = "Generación de documentos PDF oficiales con JasperReports 7.1.1 y OpenPDF 3.x")
public class ReciboEgresoPdfController {

    private static final String PDF_CACHE_CONTROL = "no-store, no-cache, must-revalidate, max-age=0";

    private final ReciboEgresoPdfService reciboEgresoPdfService;

    public ReciboEgresoPdfController(ReciboEgresoPdfService reciboEgresoPdfService) {
        this.reciboEgresoPdfService = Objects.requireNonNull(
                reciboEgresoPdfService, "reciboEgresoPdfService no puede ser nulo");
    }

    @GetMapping(value = "/{numero}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN','ACCOUNTANT','SELLER')")
    @Operation(
            summary = "Generar Recibo de Egreso en PDF",
            description = "Genera el PDF del egreso indicado (activo o anulado con aviso, marca de agua diagonal y auditoría).",
            security = @SecurityRequirement(name = OpenApiConfig.COOKIE_AUTH_SCHEME))
    @ApiResponse(
            responseCode = "200",
            description = "Documento PDF generado correctamente",
            content = @Content(mediaType = MediaType.APPLICATION_PDF_VALUE))
    @ApiResponse(
            responseCode = "400",
            description = "Número de egreso inválido (<= 0 o no numérico)",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "401",
            description = "Sin sesión activa o cuenta inactiva",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "403",
            description = "Acceso denegado o cambio de contraseña obligatorio pendiente",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "404",
            description = "Egreso inexistente",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(
            responseCode = "500",
            description = "Error interno controlado al generar el documento PDF",
            content = @Content(
                    mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<byte[]> obtenerReciboEgresoPdf(
            @Parameter(description = "Número consecutivo del egreso (> 0)", example = "1001")
            @PathVariable("numero") long numero,
            @Parameter(description = "Si es true, fuerza descarga como attachment; por defecto inline")
            @RequestParam(name = "download", defaultValue = "false") boolean download) {
        PdfDocumentResult pdf = reciboEgresoPdfService.generarReciboEgresoPdf(numero);
        ContentDisposition disposition = ContentDisposition.builder(download ? "attachment" : "inline")
                .filename(pdf.filename())
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header(HttpHeaders.CACHE_CONTROL, PDF_CACHE_CONTROL)
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(pdf.content());
    }
}
