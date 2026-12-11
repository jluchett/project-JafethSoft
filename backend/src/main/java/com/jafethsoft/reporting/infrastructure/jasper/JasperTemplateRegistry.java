package com.jafethsoft.reporting.infrastructure.jasper;

import com.jafethsoft.reporting.domain.ReportGenerationException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperReport;
import org.springframework.stereotype.Component;

/**
 * Registro y cache en memoria de plantillas JasperReports compiladas una unica vez al arrancar
 * la aplicacion (fail-fast). Prohibido compilar {@code .jrxml} por peticion HTTP (ADR-004).
 */
@Component
public class JasperTemplateRegistry {

    public static final String RECIBO_EGRESO_TEMPLATE = "reports/templates/recibo_egreso.jrxml";

    private final Map<String, JasperReport> compiledTemplates = new ConcurrentHashMap<>();

    public JasperTemplateRegistry() {
        compileAndCache(RECIBO_EGRESO_TEMPLATE);
    }

    public JasperReport getReciboEgresoReport() {
        JasperReport report = compiledTemplates.get(RECIBO_EGRESO_TEMPLATE);
        if (report == null) {
            throw new ReportGenerationException("La plantilla compilada de recibo de egreso no está disponible.");
        }
        return report;
    }

    private void compileAndCache(String classpathLocation) {
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        if (classLoader == null) {
            classLoader = JasperTemplateRegistry.class.getClassLoader();
        }
        try (InputStream stream = classLoader.getResourceAsStream(classpathLocation)) {
            if (stream == null) {
                throw new ReportGenerationException(
                        "No se encontró la plantilla JRXML en el classpath: " + classpathLocation);
            }
            JasperReport compiled = JasperCompileManager.compileReport(stream);
            if (compiled.getQuery() != null) {
                throw new ReportGenerationException(
                        "Política de seguridad violada: la plantilla " + classpathLocation
                                + " no puede contener <queryString> SQL embebido.");
            }
            compiledTemplates.put(classpathLocation, compiled);
        } catch (JRException | IOException ex) {
            throw new ReportGenerationException(
                    "Error al compilar la plantilla JRXML: " + classpathLocation, ex);
        }
    }
}
