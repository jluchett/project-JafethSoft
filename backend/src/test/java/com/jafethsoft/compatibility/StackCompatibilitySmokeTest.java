package com.jafethsoft.compatibility;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;
import net.sf.jasperreports.engine.JREmptyDataSource;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/**
 * Prueba de humo de compatibilidad de stack (ADR-011):
 * 1) Jackson 3 (tools.jackson.*) con OffsetDateTime America/Bogota y BigDecimal.
 * 2) Coexistencia en classpath con JasperReports 7.1.1 (Jackson 2 interno),
 *    jasperreports-openpdf 7.1.1 (OpenPDF 3.x), jasperreports-jdt y Apache PDFBox 3.0.8.
 */
class StackCompatibilitySmokeTest {

    private static final String STATIC_HEADER_TEXT = "JafethSoft JasperReports 7.1.1 Smoke Test";
    private static final String DYNAMIC_PARAM_TEXT = "Prueba OpenPDF 3.x + PDFBox 3.0.8";

    private static final String IN_MEMORY_JRXML_7 = """
            <?xml version="1.0" encoding="UTF-8"?>
            <jasperReport name="CompatibilitySmokeReport" language="java" pageWidth="595" pageHeight="842" columnWidth="555" leftMargin="20" rightMargin="20" topMargin="20" bottomMargin="20">
                <parameter name="reportTitle" class="java.lang.String"/>
                <title height="80">
                    <element kind="staticText" x="0" y="10" width="555" height="25">
                        <text><![CDATA[JafethSoft JasperReports 7.1.1 Smoke Test]]></text>
                    </element>
                    <element kind="textField" x="0" y="40" width="555" height="25">
                        <expression><![CDATA[$P{reportTitle}]]></expression>
                    </element>
                </title>
            </jasperReport>
            """;

    private record MonetarySampleDto(
            String concept,
            BigDecimal amount,
            OffsetDateTime recordedAt) {
    }

    @Test
    void jackson3ShouldSerializeAndDeserializeBogotaOffsetDateTimeAndBigDecimal() {
        JsonMapper jsonMapper = JsonMapper.builder()
                .defaultTimeZone(TimeZone.getTimeZone("America/Bogota"))
                .build();

        OffsetDateTime bogotaTime = OffsetDateTime.of(2026, 11, 27, 14, 35, 10, 0, ZoneOffset.ofHours(-5));
        MonetarySampleDto original = new MonetarySampleDto(
                "EGRESO DE PRUEBA",
                new BigDecimal("45000.50"),
                bogotaTime);

        String json = jsonMapper.writeValueAsString(original);

        assertThat(json)
                .contains("\"concept\":\"EGRESO DE PRUEBA\"")
                .contains("45000.50")
                .contains("2026-11-27T14:35:10-05:00");

        MonetarySampleDto deserialized = jsonMapper.readValue(json, MonetarySampleDto.class);

        assertThat(deserialized.concept()).isEqualTo(original.concept());
        assertThat(deserialized.amount()).isEqualByComparingTo("45000.50");
        assertThat(deserialized.recordedAt().isEqual(bogotaTime)).isTrue();
        assertThat(deserialized.recordedAt().getOffset()).isEqualTo(ZoneOffset.ofHours(-5));
    }

    @Test
    void jasperReports711WithOpenPdf3AndPdfBox308ShouldCompileFillExportAndExtractText() throws Exception {
        Class<?> openPdfDocumentClass = Class.forName("org.openpdf.text.Document");
        assertThat(openPdfDocumentClass).isNotNull();

        JasperReport compiledReport;
        try (ByteArrayInputStream jrxmlStream = new ByteArrayInputStream(
                IN_MEMORY_JRXML_7.getBytes(StandardCharsets.UTF_8))) {
            compiledReport = JasperCompileManager.compileReport(jrxmlStream);
        }

        Map<String, Object> parameters = new HashMap<>();
        parameters.put("reportTitle", DYNAMIC_PARAM_TEXT);

        JasperPrint jasperPrint = JasperFillManager.fillReport(
                compiledReport,
                parameters,
                new JREmptyDataSource());

        byte[] pdfBytes = JasperExportManager.exportReportToPdf(jasperPrint);

        assertThat(pdfBytes).isNotNull();
        assertThat(pdfBytes.length).isGreaterThan(100);
        assertThat(new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        try (PDDocument pdfDocument = Loader.loadPDF(pdfBytes)) {
            assertThat(pdfDocument.getNumberOfPages()).isEqualTo(1);
            String extractedText = new PDFTextStripper().getText(pdfDocument);
            assertThat(extractedText)
                    .contains(STATIC_HEADER_TEXT)
                    .contains(DYNAMIC_PARAM_TEXT);
        }
    }
}
