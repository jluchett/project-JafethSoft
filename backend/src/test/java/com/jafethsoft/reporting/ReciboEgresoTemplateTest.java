package com.jafethsoft.reporting;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import javax.imageio.ImageIO;
import net.sf.jasperreports.engine.JRParameter;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Verificacion tecnica de subtarea E5.1:
 * - Fuente unica en classpath de {@code reports/templates/recibo_egreso.jrxml} y Font Extensions
 *   {@code Liberation Sans} / {@code Liberation Sans Narrow}.
 * - Compilacion nativa JasperReports 7.1.1 (Jackson XML) y exportacion OpenPDF 3.x.
 * - Inspeccion binaria y textual con Apache PDFBox 3.0.8 para egresos ACTIVO y ANULADO,
 *   incrustacion del 100% de fuentes (cero sustitucion Helvetica), UTF-8 y StretchHeight.
 */
class ReciboEgresoTemplateTest {

    private static final String TEMPLATE_CLASSPATH = "reports/templates/recibo_egreso.jrxml";

    private static JasperReport compiledTemplate;

    public static final class TemplateSampleRow {
        private final Long numero;
        private final String numeroFormateado;
        private final String fechaFormateada;
        private final String beneficiarioNombre;
        private final BigDecimal valor;
        private final String valorFormateado;
        private final String concepto;
        private final String valorEnLetras;
        private final String estado;
        private final Boolean anulado;
        private final String creadoPorUsuario;
        private final String fechaCreacionFormateada;
        private final String anuladoPorUsuario;
        private final String fechaAnulacion;
        private final String horaAnulacion;
        private final String motivoAnulacion;

        TemplateSampleRow(
                Long numero,
                String numeroFormateado,
                String fechaFormateada,
                String beneficiarioNombre,
                BigDecimal valor,
                String valorFormateado,
                String concepto,
                String valorEnLetras,
                String estado,
                Boolean anulado,
                String creadoPorUsuario,
                String fechaCreacionFormateada,
                String anuladoPorUsuario,
                String fechaAnulacion,
                String horaAnulacion,
                String motivoAnulacion) {
            this.numero = numero;
            this.numeroFormateado = numeroFormateado;
            this.fechaFormateada = fechaFormateada;
            this.beneficiarioNombre = beneficiarioNombre;
            this.valor = valor;
            this.valorFormateado = valorFormateado;
            this.concepto = concepto;
            this.valorEnLetras = valorEnLetras;
            this.estado = estado;
            this.anulado = anulado;
            this.creadoPorUsuario = creadoPorUsuario;
            this.fechaCreacionFormateada = fechaCreacionFormateada;
            this.anuladoPorUsuario = anuladoPorUsuario;
            this.fechaAnulacion = fechaAnulacion;
            this.horaAnulacion = horaAnulacion;
            this.motivoAnulacion = motivoAnulacion;
        }

        public Long getNumero() {
            return numero;
        }

        public String getNumeroFormateado() {
            return numeroFormateado;
        }

        public String getFechaFormateada() {
            return fechaFormateada;
        }

        public String getBeneficiarioNombre() {
            return beneficiarioNombre;
        }

        public BigDecimal getValor() {
            return valor;
        }

        public String getValorFormateado() {
            return valorFormateado;
        }

        public String getConcepto() {
            return concepto;
        }

        public String getValorEnLetras() {
            return valorEnLetras;
        }

        public String getEstado() {
            return estado;
        }

        public Boolean getAnulado() {
            return anulado;
        }

        public String getCreadoPorUsuario() {
            return creadoPorUsuario;
        }

        public String getFechaCreacionFormateada() {
            return fechaCreacionFormateada;
        }

        public String getAnuladoPorUsuario() {
            return anuladoPorUsuario;
        }

        public String getFechaAnulacion() {
            return fechaAnulacion;
        }

        public String getHoraAnulacion() {
            return horaAnulacion;
        }

        public String getMotivoAnulacion() {
            return motivoAnulacion;
        }
    }

    @BeforeAll
    static void compileTemplateOnce() throws Exception {
        ClassLoader classLoader = ReciboEgresoTemplateTest.class.getClassLoader();
        assertThat(classLoader.getResource("jasperreports_extension.properties"))
                .as("jasperreports_extension.properties debe existir en la raiz del classpath")
                .isNotNull();
        assertThat(classLoader.getResource("fonts/fonts.xml"))
                .as("fonts/fonts.xml debe existir en el classpath")
                .isNotNull();
        assertThat(classLoader.getResource("fonts/liberation/LiberationSans-Regular.ttf")).isNotNull();
        assertThat(classLoader.getResource("fonts/liberation/LiberationSansNarrow-Regular.ttf")).isNotNull();

        try (InputStream templateStream = classLoader.getResourceAsStream(TEMPLATE_CLASSPATH)) {
            assertThat(templateStream)
                    .as("La plantilla %s debe estar disponible en classpath", TEMPLATE_CLASSPATH)
                    .isNotNull();
            compiledTemplate = JasperCompileManager.compileReport(templateStream);
        }
        assertThat(compiledTemplate).isNotNull();
        assertThat(compiledTemplate.getQuery())
                .as("La plantilla no debe contener <queryString> SQL embebido")
                .isNull();
    }

    @Test
    void activeReceiptShouldRenderWithEmbeddedLiberationFontsAndNoAnnulmentElements() throws Exception {
        TemplateSampleRow row = new TemplateSampleRow(
                1001L,
                "1001",
                "9 de diciembre de 2026",
                "PAPELERÍA PEÑA & COMPAÑÍA S.A.S.",
                new BigDecimal("1000.50"),
                "$ 1.001",
                "Compra de resmas de papel bond tamaño carta y marcadores permanentes.",
                "MIL UN PESOS M/L",
                "ACTIVO",
                Boolean.FALSE,
                "003 - VENDEDOR DEMO",
                "09/12/2026 14:20:00",
                null,
                null,
                null,
                null);

        Map<String, Object> params = buildBaseParameters(true, new ByteArrayInputStream(createSampleWatermarkPng()));
        byte[] pdfBytes = exportPdf(row, params);

        assertValidPdfHeader(pdfBytes);
        assertThat(pdfBytes.length).isLessThan(150_000);

        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            assertThat(document.getNumberOfPages()).isEqualTo(1);

            String text = new PDFTextStripper().getText(document);
            assertThat(text)
                    .contains("EMPRESA DEMO JAFETHSOFT")
                    .contains("NIT: 000000000-0")
                    .contains("RECIBO DE CAJA")
                    .contains("NO.")
                    .contains("1001")
                    .contains("FECHA:")
                    .contains("9 de diciembre de 2026")
                    .contains("PAGADO A:")
                    .contains("PAPELERÍA PEÑA & COMPAÑÍA S.A.S.")
                    .contains("$ 1.001")
                    .contains("POR CONCEPTO DE:")
                    .contains("Compra de resmas de papel bond tamaño carta")
                    .contains("VALOR EN LETRAS:")
                    .contains("MIL UN PESOS M/L")
                    .contains("APROBADO")
                    .contains("FIRMA DEL BENEFICIARIO:")
                    .contains("C.C. / NIT.")
                    .contains("Registrado por: 003 - VENDEDOR DEMO")
                    .contains("Impreso: 09/12/2026 14:25:00")
                    .doesNotContain("DOCUMENTO ANULADO")
                    .doesNotContain("INFORMACIÓN DE ANULACIÓN")
                    .doesNotContain("null");

            assertAllFontsEmbeddedLiberation(document);
            assertThat(countImagesInDocument(document)).isZero();
        }
    }

    @Test
    void annulledReceiptWithLongTextsAndWatermarkShouldRenderAllAnnulmentElementsAndEmbeddedFonts() throws Exception {
        String longConcepto = "Pago por suministro técnico especializado de insumos gráficos, tintas UV, "
                + "sustratos adhesivos, papel fotográfico y mantenimiento preventivo de equipos de impresión "
                + "gran formato según orden de servicio N° 4589-2026 en Ciudad Demo Principal.";
        String longMotivo = "Se anula el recibo de egreso por error de digitación en la razón social del "
                + "beneficiario y en el centro de costo asignado al proveedor externo; se acuerda emitir "
                + "un nuevo comprobante consecutivo con los datos tributarios corregidos y soporte físico "
                + "verificado por contabilidad el día 09/12/2026 conforme al procedimiento interno de "
                + "control de caja menor y auditoría contable vigente para la vigencia 2026 en la sede "
                + "principal de la compañía sin alteración del registro original.";

        assertThat(longConcepto.length()).isBetween(200, 255);
        assertThat(longMotivo.length()).isBetween(400, 500);

        TemplateSampleRow row = new TemplateSampleRow(
                999999L,
                "999999",
                "27 de noviembre de 2026",
                "DISTRIBUIDORA NACIONAL DE INSUMOS GRÁFICOS Y PUBLICITARIOS DEL CARIBE COLOMBIANO S.A.S.",
                new BigDecimal("999999999999.00"),
                "$ 999.999.999.999",
                longConcepto,
                "NOVECIENTOS NOVENTA Y NUEVE MIL NOVECIENTOS NOVENTA Y NUEVE MILLONES NOVECIENTOS NOVENTA Y NUEVE MIL NOVECIENTOS NOVENTA Y NUEVE PESOS M/L",
                "ANULADO",
                Boolean.TRUE,
                "003 - VENDEDOR DEMO",
                "27/11/2026 23:30:00",
                "001 - ADMINISTRADOR PRINCIPAL",
                "27/11/2026",
                "23:45:12",
                longMotivo);

        byte[] watermarkPng = createSampleWatermarkPng();
        Map<String, Object> params = buildBaseParameters(true, new ByteArrayInputStream(watermarkPng));
        byte[] pdfBytes = exportPdf(row, params);

        assertValidPdfHeader(pdfBytes);
        assertThat(pdfBytes.length).isLessThan(150_000);

        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            assertThat(document.getNumberOfPages()).isEqualTo(1);
            String text = new PDFTextStripper().getText(document);
            String normalizedText = text.replaceAll("\\s+", " ");
            assertThat(normalizedText)
                    .contains("DOCUMENTO ANULADO")
                    .contains("INFORMACIÓN DE ANULACIÓN")
                    .contains("Usuario:")
                    .contains("001 - ADMINISTRADOR PRINCIPAL")
                    .contains("Fecha:")
                    .contains("27/11/2026")
                    .contains("Hora:")
                    .contains("23:45:12")
                    .contains("Motivo:")
                    .contains("$ 999.999.999.999")
                    .contains("N° 4589-2026 en Ciudad Demo Principal.")
                    .contains("sin alteración del registro original.");

            assertAllFontsEmbeddedLiberation(document);
            assertThat(countImagesInDocument(document))
                    .as("Debe incrustarse la imagen de marca de agua diagonal en <background>")
                    .isGreaterThanOrEqualTo(1);
        }
    }

    @Test
    void emitterBlockShouldBeOptionalViaParameter() throws Exception {
        TemplateSampleRow row = new TemplateSampleRow(
                5L,
                "5",
                "9 de diciembre de 2026",
                "BENEFICIARIO PRUEBA",
                new BigDecimal("1000.00"),
                "$ 1.000",
                "Concepto mínimo de prueba",
                "MIL PESOS M/L",
                "ACTIVO",
                Boolean.FALSE,
                "001 - ADMIN",
                "09/12/2026 10:00:00",
                null,
                null,
                null,
                null);

        Map<String, Object> params = buildBaseParameters(false, null);
        byte[] pdfBytes = exportPdf(row, params);

        assertValidPdfHeader(pdfBytes);
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            String text = new PDFTextStripper().getText(document);
            assertThat(text)
                    .contains("RECIBO DE CAJA")
                    .contains("$ 1.000")
                    .doesNotContain("EMPRESA DEMO JAFETHSOFT")
                    .doesNotContain("NIT: 000000000-0");
            assertAllFontsEmbeddedLiberation(document);
        }
    }

    private static Map<String, Object> buildBaseParameters(boolean showEmitter, InputStream watermarkStream) {
        Map<String, Object> params = new HashMap<>();
        params.put(JRParameter.REPORT_LOCALE, Locale.forLanguageTag("es-CO"));
        params.put(JRParameter.REPORT_TIME_ZONE, TimeZone.getTimeZone("America/Bogota"));
        params.put("P_EMISOR_NOMBRE", "EMPRESA DEMO JAFETHSOFT");
        params.put("P_EMISOR_NIT", "000000000-0");
        params.put("P_EMISOR_REGIMEN", "NO RESPONSABLE DE IVA");
        params.put("P_EMISOR_DIRECCION", "CALLE DEMO 123");
        params.put("P_EMISOR_CIUDAD", "CIUDAD DEMO");
        params.put("P_EMISOR_TELEFONOS", "310 000 0000");
        params.put("P_EMISOR_EMAIL", "contacto@demo.local");
        params.put("P_MOSTRAR_DATOS_EMISOR", showEmitter);
        params.put("P_LOGO_IMAGE", null);
        params.put("P_MARCA_AGUA_IMAGE", watermarkStream);
        params.put("P_FECHA_IMPRESION", "09/12/2026 14:25:00");
        return params;
    }

    private static byte[] exportPdf(TemplateSampleRow row, Map<String, Object> params) throws Exception {
        JRBeanCollectionDataSource dataSource = new JRBeanCollectionDataSource(List.of(row));
        JasperPrint jasperPrint = JasperFillManager.fillReport(compiledTemplate, params, dataSource);
        return JasperExportManager.exportReportToPdf(jasperPrint);
    }

    private static void assertValidPdfHeader(byte[] pdfBytes) {
        assertThat(pdfBytes).isNotNull();
        assertThat(pdfBytes.length).isGreaterThan(500);
        assertThat(new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }

    private static void assertAllFontsEmbeddedLiberation(PDDocument document) throws Exception {
        List<String> fontNames = new ArrayList<>();
        for (PDPage page : document.getPages()) {
            PDResources resources = page.getResources();
            for (COSName fontKey : resources.getFontNames()) {
                PDFont font = resources.getFont(fontKey);
                assertThat(font).isNotNull();
                String name = font.getName();
                fontNames.add(name);
                assertThat(font.isEmbedded())
                        .as("La fuente %s debe estar embebida en el PDF", name)
                        .isTrue();
                assertThat(name)
                        .as("La fuente %s debe pertenecer a la familia Liberation (sin fallback Helvetica)", name)
                        .contains("LiberationSans")
                        .doesNotContain("Helvetica");
            }
        }
        assertThat(fontNames)
                .as("El PDF debe contener fuentes embebidas Liberation Sans y Liberation Sans Narrow")
                .anyMatch(name -> name.contains("LiberationSans-"))
                .anyMatch(name -> name.contains("LiberationSansNarrow"));
    }

    private static int countImagesInDocument(PDDocument document) throws Exception {
        int count = 0;
        for (PDPage page : document.getPages()) {
            PDResources resources = page.getResources();
            for (COSName xObjectName : resources.getXObjectNames()) {
                PDXObject xObject = resources.getXObject(xObjectName);
                if (xObject instanceof PDImageXObject) {
                    count++;
                }
            }
        }
        return count;
    }

    private static byte[] createSampleWatermarkPng() throws Exception {
        BufferedImage image = new BufferedImage(600, 600, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = image.createGraphics();
        try {
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2d.setColor(new Color(220, 38, 38, 42));
            g2d.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 96));
            AffineTransform original = g2d.getTransform();
            g2d.rotate(Math.toRadians(-38), 300, 300);
            g2d.drawString("ANULADO", 65, 330);
            g2d.setTransform(original);
        } finally {
            g2d.dispose();
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
