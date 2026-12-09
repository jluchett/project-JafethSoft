package com.jafethsoft.reporting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jafethsoft.reporting.domain.CompanyConfigPort;
import com.jafethsoft.reporting.domain.CompanyEmisorConfig;
import com.jafethsoft.reporting.domain.PdfDocumentResult;
import com.jafethsoft.reporting.domain.ReciboEgresoRendererPort;
import com.jafethsoft.reporting.domain.ReciboEgresoReportData;
import com.jafethsoft.reporting.domain.ReportGenerationException;
import com.jafethsoft.shared.application.MoneyFormatter;
import com.jafethsoft.shared.domain.exception.ResourceNotFoundException;
import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import com.jafethsoft.treasury.application.EgresoService;
import com.jafethsoft.treasury.domain.AnulacionInfo;
import com.jafethsoft.treasury.domain.Egreso;
import com.jafethsoft.treasury.domain.EstadoEgreso;
import com.jafethsoft.treasury.domain.UsuarioResumen;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.TimeZone;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Pruebas unitarias de {@link ReciboEgresoPdfService}: mapeo ACTIVO/ANULADO, redondeo HALF_UP sin mutar
 * BigDecimal, determinismo America/Bogota con JVM en UTC, guardia de configuracion y propagacion 400/404.
 */
@ExtendWith(MockitoExtension.class)
class ReciboEgresoPdfServiceTest {

    private static final byte[] SAMPLE_PDF = "%PDF-1.4\nsample".getBytes(StandardCharsets.US_ASCII);
    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-11-28T04:30:00Z"), ZoneOffset.UTC); // 2026-11-27 23:30:00-05:00

    @Mock
    private EgresoService egresoService;

    @Mock
    private CompanyConfigPort companyConfigPort;

    @Mock
    private ReciboEgresoRendererPort rendererPort;

    private ReciboEgresoPdfService service;

    @BeforeEach
    void setUp() {
        service = new ReciboEgresoPdfService(
                egresoService,
                companyConfigPort,
                rendererPort,
                new MoneyFormatter(),
                FIXED_CLOCK);
    }

    @Test
    void generarReciboEgresoPdfShouldMapActiveEgresoWithHalfUpAndBogotaTimezoneEvenUnderUtcJvm() {
        TimeZone previousTz = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        try {
            BigDecimal originalValor = new BigDecimal("1000.50");
            OffsetDateTime fechaLateNightBogota = OffsetDateTime.parse("2026-11-27T23:30:00-05:00");
            Egreso egreso = new Egreso(
                    10L,
                    1001L,
                    "PAPELERÍA DEMO S.A.S.",
                    originalValor,
                    "COMPRA DE INSUMOS",
                    fechaLateNightBogota,
                    "MIL UN PESOS M/L",
                    EstadoEgreso.ACTIVO,
                    new UsuarioResumen(3L, "003", "VENDEDOR DEMO"),
                    fechaLateNightBogota,
                    null);

            CompanyEmisorConfig emisor = sampleEmisor();
            when(egresoService.obtenerPorNumero(1001L)).thenReturn(egreso);
            when(companyConfigPort.findPrincipalConfig()).thenReturn(Optional.of(emisor));
            when(rendererPort.renderReciboEgresoPdf(any(), eq(emisor), eq("27/11/2026 23:30:00")))
                    .thenReturn(SAMPLE_PDF);

            PdfDocumentResult result = service.generarReciboEgresoPdf(1001L);

            assertThat(result.filename()).isEqualTo("recibo-egreso-1001.pdf");
            assertThat(result.numero()).isEqualTo(1001L);
            assertThat(result.anulado()).isFalse();
            assertThat(result.content()).isEqualTo(SAMPLE_PDF);
            assertThat(originalValor).isEqualByComparingTo("1000.50");
            assertThat(originalValor.scale()).isEqualTo(2);

            ArgumentCaptor<ReciboEgresoReportData> captor = ArgumentCaptor.forClass(ReciboEgresoReportData.class);
            verify(rendererPort).renderReciboEgresoPdf(captor.capture(), eq(emisor), eq("27/11/2026 23:30:00"));
            ReciboEgresoReportData data = captor.getValue();

            assertThat(data.getNumeroFormateado()).isEqualTo("1001");
            assertThat(data.getFechaFormateada()).isEqualTo("27 de noviembre de 2026");
            assertThat(data.getValorFormateado()).isEqualTo("$ 1.001");
            assertThat(data.getAnulado()).isFalse();
            assertThat(data.getCreadoPorUsuario()).isEqualTo("003 - VENDEDOR DEMO");
            assertThat(data.getFechaCreacionFormateada()).isEqualTo("27/11/2026 23:30:00");
            assertThat(data.getAnuladoPorUsuario()).isNull();
            assertThat(data.getMotivoAnulacion()).isNull();
        } finally {
            TimeZone.setDefault(previousTz);
        }
    }

    @Test
    void generarReciboEgresoPdfShouldMapAnnulledEgresoAuditFieldsInBogotaTimezone() {
        TimeZone previousTz = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        try {
            OffsetDateTime creado = OffsetDateTime.parse("2026-11-27T23:10:00-05:00");
            OffsetDateTime anuladoEn = OffsetDateTime.parse("2026-11-28T04:45:12Z"); // 2026-11-27 23:45:12-05:00
            Egreso egreso = new Egreso(
                    11L,
                    1002L,
                    "PROVEEDOR DEMO",
                    new BigDecimal("1000.49"),
                    "SERVICIO DEMO",
                    creado,
                    "MIL PESOS M/L",
                    EstadoEgreso.ANULADO,
                    new UsuarioResumen(3L, "003", "VENDEDOR DEMO"),
                    creado,
                    new AnulacionInfo(
                            new UsuarioResumen(1L, "001", "ADMINISTRADOR PRINCIPAL"),
                            anuladoEn,
                            "Error en el concepto registrado"));

            CompanyEmisorConfig emisor = sampleEmisor();
            when(egresoService.obtenerPorNumero(1002L)).thenReturn(egreso);
            when(companyConfigPort.findPrincipalConfig()).thenReturn(Optional.of(emisor));
            when(rendererPort.renderReciboEgresoPdf(any(), eq(emisor), eq("27/11/2026 23:30:00")))
                    .thenReturn(SAMPLE_PDF);

            PdfDocumentResult result = service.generarReciboEgresoPdf(1002L);

            assertThat(result.anulado()).isTrue();
            assertThat(result.filename()).isEqualTo("recibo-egreso-1002.pdf");

            ArgumentCaptor<ReciboEgresoReportData> captor = ArgumentCaptor.forClass(ReciboEgresoReportData.class);
            verify(rendererPort).renderReciboEgresoPdf(captor.capture(), eq(emisor), eq("27/11/2026 23:30:00"));
            ReciboEgresoReportData data = captor.getValue();

            assertThat(data.getValorFormateado()).isEqualTo("$ 1.000");
            assertThat(data.getAnulado()).isTrue();
            assertThat(data.getAnuladoPorUsuario()).isEqualTo("001 - ADMINISTRADOR PRINCIPAL");
            assertThat(data.getFechaAnulacion()).isEqualTo("27/11/2026");
            assertThat(data.getHoraAnulacion()).isEqualTo("23:45:12");
            assertThat(data.getMotivoAnulacion()).isEqualTo("Error en el concepto registrado");
        } finally {
            TimeZone.setDefault(previousTz);
        }
    }

    @Test
    void generarReciboEgresoPdfShouldFailExplicitlyWhenCompanyConfigMissing() {
        OffsetDateTime ahora = OffsetDateTime.parse("2026-12-09T14:00:00-05:00");
        Egreso egreso = new Egreso(
                1L,
                1L,
                "BENEFICIARIO",
                new BigDecimal("1000.00"),
                "CONCEPTO",
                ahora,
                "MIL PESOS M/L",
                EstadoEgreso.ACTIVO,
                new UsuarioResumen(1L, "001", "ADMIN"),
                ahora,
                null);

        when(egresoService.obtenerPorNumero(1L)).thenReturn(egreso);
        when(companyConfigPort.findPrincipalConfig()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.generarReciboEgresoPdf(1L))
                .isInstanceOf(ReportGenerationException.class)
                .hasMessageContaining("configuración principal");
    }

    @Test
    void generarReciboEgresoPdfShouldPropagateNotFoundAndValidationExceptions() {
        when(egresoService.obtenerPorNumero(999L))
                .thenThrow(new ResourceNotFoundException("No existe un egreso registrado con el número 999."));
        when(egresoService.obtenerPorNumero(0L))
                .thenThrow(new ValidationDomainException("numero", "El número de egreso debe ser mayor que cero."));

        assertThatThrownBy(() -> service.generarReciboEgresoPdf(999L))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.generarReciboEgresoPdf(0L))
                .isInstanceOf(ValidationDomainException.class);
    }

    private static CompanyEmisorConfig sampleEmisor() {
        return new CompanyEmisorConfig(
                "EMPRESA DEMO JAFETHSOFT",
                "JAFETHSOFT DEMO",
                "000000000-0",
                "NO RESPONSABLE DE IVA",
                "CALLE DEMO 123",
                "CIUDAD DEMO",
                "3000000000",
                null,
                "contacto@demo.local",
                null,
                "CARTA");
    }
}
