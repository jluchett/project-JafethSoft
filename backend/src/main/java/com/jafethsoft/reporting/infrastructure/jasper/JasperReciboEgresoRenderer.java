package com.jafethsoft.reporting.infrastructure.jasper;

import com.jafethsoft.reporting.domain.CompanyEmisorConfig;
import com.jafethsoft.reporting.domain.ReciboEgresoRendererPort;
import com.jafethsoft.reporting.domain.ReciboEgresoReportData;
import com.jafethsoft.reporting.domain.ReportGenerationException;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TimeZone;
import java.util.regex.Pattern;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRParameter;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import org.springframework.stereotype.Component;

/**
 * Adaptador JasperReports 7.1.1 + OpenPDF 3.x para renderizado determinista del Recibo de Egreso.
 */
@Component
public class JasperReciboEgresoRenderer implements ReciboEgresoRendererPort {

    private static final Locale ES_CO_LOCALE = Locale.forLanguageTag("es-CO");
    private static final TimeZone BOGOTA_TIME_ZONE = TimeZone.getTimeZone("America/Bogota");
    private static final String SAFE_LOGO_PREFIX = "reports/assets/";
    private static final Pattern SAFE_LOGO_FILENAME =
            Pattern.compile("^[a-zA-Z0-9._-]+\\.(png|jpg|jpeg)$", Pattern.CASE_INSENSITIVE);
    private static final String WATERMARK_ANULADO = "ANULADO";

    private final JasperTemplateRegistry templateRegistry;
    private final WatermarkImageFactory watermarkImageFactory;

    public JasperReciboEgresoRenderer(
            JasperTemplateRegistry templateRegistry,
            WatermarkImageFactory watermarkImageFactory) {
        this.templateRegistry = Objects.requireNonNull(templateRegistry, "templateRegistry no puede ser nulo");
        this.watermarkImageFactory = Objects.requireNonNull(
                watermarkImageFactory, "watermarkImageFactory no puede ser nulo");
    }

    @Override
    public byte[] renderReciboEgresoPdf(
            ReciboEgresoReportData reportData,
            CompanyEmisorConfig emisorConfig,
            String fechaImpresionFormateada) {
        Objects.requireNonNull(reportData, "reportData no puede ser nulo");
        Objects.requireNonNull(emisorConfig, "emisorConfig no puede ser nulo");

        JasperReport compiledReport = templateRegistry.getReciboEgresoReport();

        try (InputStream logoStream = openSafeClasspathLogo(emisorConfig.logoPath());
                InputStream watermarkStream = Boolean.TRUE.equals(reportData.getAnulado())
                        ? watermarkImageFactory.createWatermarkStream(WATERMARK_ANULADO)
                        : null) {

            Map<String, Object> parameters = new HashMap<>();
            parameters.put(JRParameter.REPORT_LOCALE, ES_CO_LOCALE);
            parameters.put(JRParameter.REPORT_TIME_ZONE, BOGOTA_TIME_ZONE);
            parameters.put("P_EMISOR_NOMBRE", emisorConfig.displayName());
            parameters.put("P_EMISOR_NIT", emisorConfig.nit());
            parameters.put("P_EMISOR_REGIMEN", emisorConfig.regimenTributario());
            parameters.put("P_EMISOR_DIRECCION", emisorConfig.direccion());
            parameters.put("P_EMISOR_CIUDAD", emisorConfig.ciudad());
            parameters.put("P_EMISOR_TELEFONOS", emisorConfig.telefonosFormateados());
            parameters.put("P_EMISOR_EMAIL", emisorConfig.email());
            parameters.put("P_MOSTRAR_DATOS_EMISOR", Boolean.TRUE);
            parameters.put("P_LOGO_IMAGE", logoStream);
            parameters.put("P_MARCA_AGUA_IMAGE", watermarkStream);
            parameters.put("P_FECHA_IMPRESION", fechaImpresionFormateada);

            JRBeanCollectionDataSource dataSource = new JRBeanCollectionDataSource(List.of(reportData));
            JasperPrint jasperPrint = JasperFillManager.fillReport(compiledReport, parameters, dataSource);
            return JasperExportManager.exportReportToPdf(jasperPrint);
        } catch (JRException | IOException ex) {
            throw new ReportGenerationException(
                    "No fue posible generar el recibo PDF del egreso #" + reportData.getNumero(), ex);
        }
    }

    /**
     * Carga segura de logo exclusivamente desde {@code classpath:reports/assets/<archivo>} para
     * impedir Path Traversal o lecturas arbitrarias del sistema de archivos.
     */
    private static InputStream openSafeClasspathLogo(String rawLogoPath) {
        if (rawLogoPath == null || rawLogoPath.isBlank()) {
            return null;
        }
        String normalized = rawLogoPath.strip();
        if (normalized.startsWith(SAFE_LOGO_PREFIX)) {
            normalized = normalized.substring(SAFE_LOGO_PREFIX.length());
        }
        if (!SAFE_LOGO_FILENAME.matcher(normalized).matches() || normalized.contains("..")) {
            return null;
        }
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        if (classLoader == null) {
            classLoader = JasperReciboEgresoRenderer.class.getClassLoader();
        }
        return classLoader.getResourceAsStream(SAFE_LOGO_PREFIX + normalized);
    }
}
