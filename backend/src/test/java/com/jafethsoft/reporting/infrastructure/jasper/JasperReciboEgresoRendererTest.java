package com.jafethsoft.reporting.infrastructure.jasper;

import static org.assertj.core.api.Assertions.assertThat;

import com.jafethsoft.reporting.domain.CompanyEmisorConfig;
import com.jafethsoft.reporting.domain.ReciboEgresoReportData;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

/**
 * Pruebas de infraestructura JasperReports 7.1.1: cache de compilacion, generador de marca de agua
 * diagonal con Liberation Sans Bold, proteccion anti-Path-Traversal en logoPath y renderizado literal
 * con {@code markup="none"}.
 */
class JasperReciboEgresoRendererTest {

    private static final List<String> REQUIRED_FONTS = List.of(
            "fonts/liberation/LiberationSans-Regular.ttf",
            "fonts/liberation/LiberationSans-Bold.ttf",
            "fonts/liberation/LiberationSans-Italic.ttf",
            "fonts/liberation/LiberationSans-BoldItalic.ttf",
            "fonts/liberation/LiberationSansNarrow-Regular.ttf",
            "fonts/liberation/LiberationSansNarrow-Bold.ttf",
            "fonts/liberation/LiberationSansNarrow-Italic.ttf",
            "fonts/liberation/LiberationSansNarrow-BoldItalic.ttf");

    @Test
    void allEightOfficialLiberationFontFilesShouldBePresentInClasspath() {
        ClassLoader classLoader = getClass().getClassLoader();
        for (String fontPath : REQUIRED_FONTS) {
            assertThat(classLoader.getResource(fontPath))
                    .as("La fuente oficial %s debe existir en el classpath", fontPath)
                    .isNotNull();
        }
    }

    @Test
    void templateRegistryAndWatermarkFactoryShouldCacheCompiledArtifacts() {
        JasperTemplateRegistry registry = new JasperTemplateRegistry();
        assertThat(registry.getReciboEgresoReport()).isSameAs(registry.getReciboEgresoReport());

        WatermarkImageFactory watermarkFactory = new WatermarkImageFactory();
        byte[] anuladoFirst = watermarkFactory.getWatermarkBytes("ANULADO");
        byte[] anuladoSecond = watermarkFactory.getWatermarkBytes(" anulado ");
        byte[] anulada = watermarkFactory.getWatermarkBytes("ANULADA");

        assertThat(anuladoFirst).isEqualTo(anuladoSecond);
        assertThat(anuladoFirst).isNotSameAs(anuladoSecond);
        assertThat(anuladoFirst.length).isGreaterThan(1_000);
        assertThat(anulada.length).isGreaterThan(1_000);
        // PNG magic bytes: 89 50 4E 47
        assertThat(anuladoFirst[0]).isEqualTo((byte) 0x89);
        assertThat(anuladoFirst[1]).isEqualTo((byte) 'P');
        assertThat(anuladoFirst[2]).isEqualTo((byte) 'N');
        assertThat(anuladoFirst[3]).isEqualTo((byte) 'G');
    }

    @Test
    void rendererShouldHandleMarkupLiterallyIgnorePathTraversalLogoAndEmbedWatermarkOnlyWhenAnnulled()
            throws Exception {
        JasperReciboEgresoRenderer renderer = new JasperReciboEgresoRenderer(
                new JasperTemplateRegistry(),
                new WatermarkImageFactory());

        CompanyEmisorConfig emisorWithTraversalLogo = new CompanyEmisorConfig(
                "EMPRESA DEMO",
                "JAFETHSOFT DEMO",
                "000000000-0",
                "NO RESPONSABLE DE IVA",
                "CALLE DEMO 123",
                "CIUDAD DEMO",
                "3000000000",
                "3100000000",
                "demo@jafethsoft.local",
                "../../etc/passwd",
                "CARTA");

        ReciboEgresoReportData activeData = new ReciboEgresoReportData(
                50L,
                "50",
                "9 de diciembre de 2026",
                "<b>BENEFICIARIO</b> & <style isBold=\"true\">TEST</style>",
                new BigDecimal("1500.50"),
                "$ 1.501",
                "Concepto con etiquetas <script>alert(1)</script> & texto normal",
                "MIL QUINIENTOS UN PESOS M/L",
                "ACTIVO",
                false,
                "003 - VENDEDOR",
                "09/12/2026 15:00:00",
                null,
                null,
                null,
                null);

        byte[] activePdf = renderer.renderReciboEgresoPdf(activeData, emisorWithTraversalLogo, "09/12/2026 15:01:00");
        assertThat(new String(activePdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        try (PDDocument doc = Loader.loadPDF(activePdf)) {
            String text = new PDFTextStripper().getText(doc);
            assertThat(text)
                    .contains("<b>BENEFICIARIO</b> & <style isBold=\"true\">TEST</style>")
                    .contains("<script>alert(1)</script>")
                    .contains("Tel: 3000000000 / 3100000000")
                    .doesNotContain("DOCUMENTO ANULADO");
            assertThat(countImages(doc)).isZero();
        }

        ReciboEgresoReportData annulledData = new ReciboEgresoReportData(
                51L,
                "51",
                "9 de diciembre de 2026",
                "BENEFICIARIO ANULADO",
                new BigDecimal("2000.00"),
                "$ 2.000",
                "Concepto anulado",
                "DOS MIL PESOS M/L",
                "ANULADO",
                true,
                "003 - VENDEDOR",
                "09/12/2026 15:00:00",
                "001 - ADMIN",
                "09/12/2026",
                "15:05:00",
                "Motivo de prueba de anulación");

        byte[] annulledPdf = renderer.renderReciboEgresoPdf(
                annulledData, emisorWithTraversalLogo, "09/12/2026 15:10:00");
        assertThat(new String(annulledPdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        try (PDDocument doc = Loader.loadPDF(annulledPdf)) {
            String text = new PDFTextStripper().getText(doc);
            assertThat(text)
                    .contains("DOCUMENTO ANULADO")
                    .contains("INFORMACIÓN DE ANULACIÓN")
                    .contains("001 - ADMIN")
                    .contains("Motivo de prueba de anulación");
            assertThat(countImages(doc)).isGreaterThanOrEqualTo(1);
        }
    }

    private static int countImages(PDDocument doc) throws Exception {
        int count = 0;
        for (PDPage page : doc.getPages()) {
            PDResources resources = page.getResources();
            for (COSName name : resources.getXObjectNames()) {
                if (resources.getXObject(name) instanceof PDImageXObject) {
                    count++;
                }
            }
        }
        return count;
    }
}
