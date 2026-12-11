package com.jafethsoft.reporting.application;

import com.jafethsoft.reporting.domain.CompanyConfigPort;
import com.jafethsoft.reporting.domain.CompanyEmisorConfig;
import com.jafethsoft.reporting.domain.PdfDocumentResult;
import com.jafethsoft.reporting.domain.ReciboEgresoRendererPort;
import com.jafethsoft.reporting.domain.ReciboEgresoReportData;
import com.jafethsoft.reporting.domain.ReportGenerationException;
import com.jafethsoft.shared.application.MoneyFormatter;
import com.jafethsoft.shared.config.TimeConfig;
import com.jafethsoft.treasury.application.EgresoService;
import com.jafethsoft.treasury.domain.AnulacionInfo;
import com.jafethsoft.treasury.domain.Egreso;
import com.jafethsoft.treasury.domain.EstadoEgreso;
import com.jafethsoft.treasury.domain.UsuarioResumen;
import java.time.Clock;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import org.springframework.stereotype.Service;

/**
 * Servicio de aplicacion para la generacion del Recibo de Egreso en PDF (ADR-004, ADR-008, DEC-IMPL-18).
 *
 * <p>Reutiliza {@link EgresoService#obtenerPorNumero(long)} y {@link MoneyFormatter} sin acoplarse a
 * entidades JPA ni mantener transacciones JDBC abiertas durante el renderizado PDF.</p>
 */
@Service
public class ReciboEgresoPdfService {

    private static final Locale ES_CO_LOCALE = Locale.forLanguageTag("es-CO");
    private static final DateTimeFormatter FECHA_LARGA_FORMATTER =
            DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", ES_CO_LOCALE);
    private static final DateTimeFormatter FECHA_CORTA_FORMATTER =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT);
    private static final DateTimeFormatter HORA_FORMATTER =
            DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT);
    private static final DateTimeFormatter FECHA_HORA_FORMATTER =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss", Locale.ROOT);

    private final EgresoService egresoService;
    private final CompanyConfigPort companyConfigPort;
    private final ReciboEgresoRendererPort rendererPort;
    private final MoneyFormatter moneyFormatter;
    private final Clock clock;

    public ReciboEgresoPdfService(
            EgresoService egresoService,
            CompanyConfigPort companyConfigPort,
            ReciboEgresoRendererPort rendererPort,
            MoneyFormatter moneyFormatter,
            Clock clock) {
        this.egresoService = Objects.requireNonNull(egresoService, "egresoService no puede ser nulo");
        this.companyConfigPort = Objects.requireNonNull(companyConfigPort, "companyConfigPort no puede ser nulo");
        this.rendererPort = Objects.requireNonNull(rendererPort, "rendererPort no puede ser nulo");
        this.moneyFormatter = Objects.requireNonNull(moneyFormatter, "moneyFormatter no puede ser nulo");
        this.clock = Objects.requireNonNull(clock, "clock no puede ser nulo");
    }

    public PdfDocumentResult generarReciboEgresoPdf(long numero) {
        Egreso egreso = egresoService.obtenerPorNumero(numero);
        CompanyEmisorConfig emisorConfig = companyConfigPort.findPrincipalConfig()
                .orElseThrow(() -> new ReportGenerationException(
                        "No se encontró la configuración principal de la empresa para generar el PDF."));

        ReciboEgresoReportData reportData = mapToReportData(egreso);
        String fechaImpresion = ZonedDateTime.now(clock)
                .withZoneSameInstant(TimeConfig.BOGOTA_ZONE)
                .format(FECHA_HORA_FORMATTER);

        byte[] pdfBytes = rendererPort.renderReciboEgresoPdf(reportData, emisorConfig, fechaImpresion);
        String filename = "recibo-egreso-" + egreso.numero() + ".pdf";
        return new PdfDocumentResult(pdfBytes, filename, egreso.numero(), Boolean.TRUE.equals(reportData.getAnulado()));
    }

    private ReciboEgresoReportData mapToReportData(Egreso egreso) {
        ZonedDateTime fechaBogota = egreso.fecha().atZoneSameInstant(TimeConfig.BOGOTA_ZONE);
        ZonedDateTime creadoEnBogota = egreso.creadoEn().atZoneSameInstant(TimeConfig.BOGOTA_ZONE);
        boolean anulado = egreso.estado() == EstadoEgreso.ANULADO;

        String anuladoPorUsuario = null;
        String fechaAnulacion = null;
        String horaAnulacion = null;
        String motivoAnulacion = null;

        if (anulado) {
            AnulacionInfo anulacion = egreso.anulacion();
            if (anulacion == null) {
                throw new ReportGenerationException(
                        "Inconsistencia de auditoría: el egreso anulado #" + egreso.numero()
                                + " no posee datos de anulación.");
            }
            ZonedDateTime anuladoEnBogota = anulacion.anuladoEn().atZoneSameInstant(TimeConfig.BOGOTA_ZONE);
            anuladoPorUsuario = formatUsuario(anulacion.anuladoPor());
            fechaAnulacion = anuladoEnBogota.format(FECHA_CORTA_FORMATTER);
            horaAnulacion = anuladoEnBogota.format(HORA_FORMATTER);
            motivoAnulacion = anulacion.motivo();
        }

        return new ReciboEgresoReportData(
                egreso.numero(),
                String.valueOf(egreso.numero()),
                fechaBogota.format(FECHA_LARGA_FORMATTER),
                egreso.nombre(),
                egreso.valor(),
                moneyFormatter.formatearCopSinDecimales(egreso.valor()),
                egreso.concepto(),
                egreso.letras(),
                egreso.estado().name(),
                anulado,
                formatUsuario(egreso.creadoPor()),
                creadoEnBogota.format(FECHA_HORA_FORMATTER),
                anuladoPorUsuario,
                fechaAnulacion,
                horaAnulacion,
                motivoAnulacion);
    }

    private static String formatUsuario(UsuarioResumen usuario) {
        return usuario.codigo() + " - " + usuario.nombre();
    }
}
