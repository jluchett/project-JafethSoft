package com.jafethsoft.reporting.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.jafethsoft.auth.application.LoginRateLimitService;
import com.jafethsoft.auth.domain.RoleCode;
import com.jafethsoft.auth.domain.UserAccountPort;
import com.jafethsoft.auth.integration.MutableTestClock;
import com.jafethsoft.shared.infrastructure.flyway.SafeTestFlywayCleanGuard;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Suite HTTP E2E de Etapa E5.3 sobre Tomcat 11 ({@code RANDOM_PORT}) y PostgreSQL 16.3
 * ({@code jafethsoft_test}) cubriendo {@code TC-PDF-01..04}, {@code DEC-IMPL-18}:
 * RBAC 3 roles + {@code must_change_password} + {@code activo=false} + CWE-436,
 * cabeceras {@code SAMEORIGIN}+CSP exclusivas del PDF vs {@code DENY} en API JSON,
 * PDF activo y anulado con extraccion textual, renderizado visual ({@link PDFRenderer}),
 * fuentes Liberation 100% embebidas, {@code HALF_UP} sin mutar BD, determinismo
 * {@code America/Bogota} con JVM en UTC, errores RFC 9457 y concurrencia multi-hilo.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.hikari.maximum-pool-size=15",
                "spring.datasource.hikari.minimum-idle=2"
        })
@ActiveProfiles("test")
@Import(MutableTestClock.TestClockConfig.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ReciboEgresoPdfIT {

    private static final String TEST_PASSWORD = "ClaveSeguraE53#2026!";

    @LocalServerPort
    private int port;

    private final UserAccountPort userAccountPort;
    private final LoginRateLimitService loginRateLimitService;
    private final PasswordEncoder passwordEncoder;
    private final MutableTestClock mutableTestClock;
    private final PlatformTransactionManager transactionManager;
    private final JdbcTemplate jdbcTemplate;
    private final Flyway flyway;
    private final SafeTestFlywayCleanGuard safeTestFlywayCleanGuard;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Autowired
    ReciboEgresoPdfIT(
            UserAccountPort userAccountPort,
            LoginRateLimitService loginRateLimitService,
            PasswordEncoder passwordEncoder,
            MutableTestClock mutableTestClock,
            PlatformTransactionManager transactionManager,
            JdbcTemplate jdbcTemplate,
            Flyway flyway,
            SafeTestFlywayCleanGuard safeTestFlywayCleanGuard) {
        this.userAccountPort = userAccountPort;
        this.loginRateLimitService = loginRateLimitService;
        this.passwordEncoder = passwordEncoder;
        this.mutableTestClock = mutableTestClock;
        this.transactionManager = transactionManager;
        this.jdbcTemplate = jdbcTemplate;
        this.flyway = flyway;
        this.safeTestFlywayCleanGuard = safeTestFlywayCleanGuard;
    }

    @BeforeEach
    void setUp() {
        String currentDatabase = jdbcTemplate.queryForObject("SELECT current_database()", String.class);
        assertThat(currentDatabase).isEqualTo(SafeTestFlywayCleanGuard.ALLOWED_TEST_DATABASE);
        safeTestFlywayCleanGuard.cleanAndMigrateTestDatabase(flyway);
        mutableTestClock.advance(Duration.ofMinutes(20));
        loginRateLimitService.clear();
    }

    @AfterAll
    void cleanUpTestDatabase() {
        safeTestFlywayCleanGuard.cleanAndMigrateTestDatabase(flyway);
    }

    @Test
    void rbacAuthMustChangeInactiveAndSecurityHeadersShouldBeEnforcedEndToEnd() throws Exception {
        insertUser("001", "ADMINISTRADOR IT", RoleCode.ADMIN, true, false);
        insertUser("002", "CONTADOR IT", RoleCode.ACCOUNTANT, true, false);
        insertUser("003", "VENDEDOR IT", RoleCode.SELLER, true, false);
        insertUser("004", "ADMIN CAMBIO CLAVE", RoleCode.ADMIN, true, true);
        insertUser("005", "VENDEDOR A DESACTIVAR", RoleCode.SELLER, true, false);

        SessionClient admin = login("001", TEST_PASSWORD);
        SessionClient accountant = login("002", TEST_PASSWORD);
        SessionClient seller = login("003", TEST_PASSWORD);
        SessionClient mustChange = login("004", TEST_PASSWORD);
        SessionClient toDeactivate = login("005", TEST_PASSWORD);

        // CSRF obligatorio en creacion de egreso
        HttpResponse<String> missingCsrf = postJsonWithoutCsrf(
                seller, "/api/v1/egresos",
                "{\"nombre\":\"BENEFICIARIO CSRF\",\"valor\":1500.00,\"concepto\":\"PRUEBA CSRF\"}");
        assertThat(missingCsrf.statusCode()).isEqualTo(403);

        long numero = createEgreso(seller, "BENEFICIARIO RBAC", new BigDecimal("1500.00"), "PRUEBA RBAC PDF");

        // Anonimo -> 401 RFC 9457
        HttpClient anonymous = HttpClient.newHttpClient();
        HttpResponse<byte[]> anonResp = anonymous.send(
                HttpRequest.newBuilder(uri("/api/v1/egresos/" + numero + "/pdf")).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertThat(anonResp.statusCode()).isEqualTo(401);
        assertThat(anonResp.headers().firstValue(HttpHeaders.CONTENT_TYPE).orElse(""))
                .contains(MediaType.APPLICATION_PROBLEM_JSON_VALUE);

        // must_change_password -> 403 en ruta normal y en ruta percent-encoded (CWE-436)
        HttpResponse<byte[]> mustChangeResp = getBytes(mustChange, "/api/v1/egresos/" + numero + "/pdf");
        assertThat(mustChangeResp.statusCode()).isEqualTo(403);
        assertThat(new String(mustChangeResp.body(), StandardCharsets.UTF_8))
                .contains("password-change-required");

        HttpResponse<byte[]> encodedResp = getBytes(mustChange, "/%61pi/v1/egresos/" + numero + "/pdf");
        assertThat(encodedResp.statusCode()).isIn(400, 403);

        // Los 3 roles autorizados descargan PDF con cabeceras DEC-IMPL-18
        for (SessionClient client : List.of(admin, accountant, seller)) {
            HttpResponse<byte[]> pdfResp = getBytes(client, "/api/v1/egresos/" + numero + "/pdf");
            assertThat(pdfResp.statusCode()).isEqualTo(200);
            assertThat(pdfResp.headers().firstValue(HttpHeaders.CONTENT_TYPE).orElse(""))
                    .startsWith(MediaType.APPLICATION_PDF_VALUE);
            assertThat(pdfResp.headers().firstValue(HttpHeaders.CONTENT_DISPOSITION).orElse(""))
                    .isEqualTo("inline; filename=\"recibo-egreso-" + numero + ".pdf\"");
            assertThat(pdfResp.headers().firstValue(HttpHeaders.CACHE_CONTROL).orElse(""))
                    .contains("no-store");
            assertThat(pdfResp.headers().firstValue(HttpHeaders.PRAGMA).orElse(""))
                    .isEqualTo("no-cache");
            assertThat(pdfResp.headers().firstValue("X-Content-Type-Options").orElse(""))
                    .isEqualTo("nosniff");
            assertThat(pdfResp.headers().firstValue("X-Frame-Options").orElse(""))
                    .isEqualTo("SAMEORIGIN");
            assertThat(pdfResp.headers().firstValue("Content-Security-Policy").orElse(""))
                    .isEqualTo("default-src 'none'; frame-ancestors 'self'");
            assertThat(pdfResp.headers().firstValue("Referrer-Policy").orElse(""))
                    .isEqualTo("no-referrer");
            assertValidPdfHeader(pdfResp.body());
        }

        // download=true -> attachment
        HttpResponse<byte[]> downloadResp = getBytes(accountant, "/api/v1/egresos/" + numero + "/pdf?download=true");
        assertThat(downloadResp.statusCode()).isEqualTo(200);
        assertThat(downloadResp.headers().firstValue(HttpHeaders.CONTENT_DISPOSITION).orElse(""))
                .isEqualTo("attachment; filename=\"recibo-egreso-" + numero + ".pdf\"");

        // Endpoints JSON conservan X-Frame-Options: DENY sin CSP de PDF
        for (String jsonPath : List.of("/api/v1/egresos", "/api/v1/auth/me")) {
            HttpResponse<byte[]> jsonResp = getBytes(admin, jsonPath);
            assertThat(jsonResp.statusCode()).isEqualTo(200);
            assertThat(jsonResp.headers().firstValue("X-Frame-Options").orElse("")).isEqualTo("DENY");
            assertThat(jsonResp.headers().firstValue("Content-Security-Policy")).isEmpty();
        }

        // Usuario desactivado -> 401 inmediato + expiracion JSESSIONID
        jdbcTemplate.update("UPDATE usuarios SET activo = FALSE WHERE codigo = '005'");
        HttpResponse<byte[]> inactiveResp = getBytes(toDeactivate, "/api/v1/egresos/" + numero + "/pdf");
        assertThat(inactiveResp.statusCode()).isEqualTo(401);
        assertThat(inactiveResp.headers().allValues(HttpHeaders.SET_COOKIE))
                .anyMatch(cookie -> cookie.contains("JSESSIONID=") && cookie.contains("Max-Age=0"));
    }

    @Test
    void activeReceiptPdfShouldRenderExactTextHalfUpEmbeddedFontsAndVisualPage() throws Exception {
        insertUser("003", "VENDEDOR ACTIVO", RoleCode.SELLER, true, false);
        Instant lateNightBogota = Instant.parse("2026-11-28T04:30:00Z"); // 2026-11-27 23:30:00-05:00
        mutableTestClock.setInstant(lateNightBogota);

        TimeZone previousTz = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        try {
            SessionClient seller = login("003", TEST_PASSWORD);
            long numero = createEgreso(
                    seller,
                    "PAPELERÍA PEÑA & COMPAÑÍA S.A.S.",
                    new BigDecimal("1002.50"),
                    "Compra de resmas de papel bond tamaño carta N° 12-2026.");

            // Verificar NUMERIC(14,2) intacto en PostgreSQL
            BigDecimal dbValor = jdbcTemplate.queryForObject(
                    "SELECT valor FROM caja_menor WHERE numero = ?", BigDecimal.class, numero);
            assertThat(dbValor).isEqualByComparingTo("1002.50");
            assertThat(dbValor.scale()).isEqualTo(2);

            HttpResponse<byte[]> pdfResp = getBytes(seller, "/api/v1/egresos/" + numero + "/pdf");
            assertThat(pdfResp.statusCode()).isEqualTo(200);
            byte[] pdfBytes = pdfResp.body();
            assertValidPdfHeader(pdfBytes);
            assertThat(pdfBytes.length).isLessThan(150_000);

            try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
                assertThat(doc.getNumberOfPages()).isEqualTo(1);
                String text = new PDFTextStripper().getText(doc);
                assertThat(text)
                        .contains("RECIBO DE CAJA")
                        .contains("NO.")
                        .contains(String.valueOf(numero))
                        .contains("27 de noviembre de 2026")
                        .contains("PAPELERÍA PEÑA & COMPAÑÍA S.A.S.")
                        .contains("$ 1.003") // HALF_UP (descarta HALF_EVEN $ 1.002)
                        .contains("MIL TRES PESOS M/L")
                        .contains("Compra de resmas de papel bond tamaño carta N° 12-2026.")
                        .contains("Registrado por: 003 - VENDEDOR ACTIVO (27/11/2026 23:30:00)")
                        .contains("Impreso: 27/11/2026 23:30:00")
                        .doesNotContain("DOCUMENTO ANULADO")
                        .doesNotContain("INFORMACIÓN DE ANULACIÓN")
                        .doesNotContain("null");

                assertAllFontsEmbeddedLiberation(doc);
                assertThat(countImages(doc)).isZero();

                // Inspeccion visual real mediante PDFRenderer (150 DPI, Letter ~ 1275x1650 px)
                BufferedImage rendered = new PDFRenderer(doc).renderImageWithDPI(0, 150f);
                assertThat(rendered.getWidth()).isBetween(1250, 1300);
                assertThat(rendered.getHeight()).isBetween(1620, 1680);
                assertThat(countDarkPixels(rendered, 0, rendered.getHeight())).isGreaterThan(5_000);
                // Cero pixeles de franja roja #B91C1C en el area izquierda del encabezado (sin confundir con el numero rojo a la derecha)
                assertThat(countRedBannerPixels(rendered, 0, 140, 0, rendered.getWidth() / 2)).isZero();
            }
        } finally {
            TimeZone.setDefault(previousTz);
        }
    }

    @Test
    void annulledReceiptPdfShouldRenderBannerDiagonalWatermarkAuditAndLongTextsVisually() throws Exception {
        insertUser("001", "ADMINISTRADOR IT", RoleCode.ADMIN, true, false);
        insertUser("003", "VENDEDOR IT", RoleCode.SELLER, true, false);

        mutableTestClock.setInstant(Instant.parse("2026-11-28T04:10:00Z")); // 2026-11-27 23:10:00-05:00
        SessionClient seller = login("003", TEST_PASSWORD);
        SessionClient admin = login("001", TEST_PASSWORD);

        String longConcepto = "Pago por suministro técnico especializado de insumos gráficos, tintas UV, "
                + "sustratos adhesivos, papel fotográfico y mantenimiento preventivo de equipos de impresión "
                + "gran formato según orden de servicio N° 4589-2026 en Ciudad Demo Principal.";
        String longMotivo = "Se anula el recibo de egreso por error de digitación en la razón social del "
                + "beneficiario y en el centro de costo asignado al proveedor externo; se acuerda emitir "
                + "un nuevo comprobante consecutivo con los datos tributarios corregidos y soporte físico "
                + "verificado por contabilidad conforme al procedimiento interno de control de caja menor "
                + "y auditoría contable vigente para la vigencia 2026 sin alteración del registro original.";

        long numero = createEgreso(
                seller,
                "DISTRIBUIDORA NACIONAL DE INSUMOS GRÁFICOS Y PUBLICITARIOS DEMO S.A.S.",
                new BigDecimal("1000.49"),
                longConcepto);

        mutableTestClock.setInstant(Instant.parse("2026-11-28T04:25:12Z")); // 2026-11-27 23:25:12-05:00 (dentro del timeout de 30m)
        annulEgreso(admin, numero, longMotivo);

        HttpResponse<byte[]> pdfResp = getBytes(admin, "/api/v1/egresos/" + numero + "/pdf");
        assertThat(pdfResp.statusCode()).isEqualTo(200);
        byte[] pdfBytes = pdfResp.body();
        assertValidPdfHeader(pdfBytes);
        assertThat(pdfBytes.length).isLessThan(150_000);

        try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
            assertThat(doc.getNumberOfPages()).isEqualTo(1);
            String normalizedText = new PDFTextStripper().getText(doc).replaceAll("\\s+", " ");
            assertThat(normalizedText)
                    .contains("DOCUMENTO ANULADO")
                    .contains("$ 1.000") // HALF_UP de 1000.49
                    .contains("INFORMACIÓN DE ANULACIÓN")
                    .contains("Usuario:")
                    .contains("001 - ADMINISTRADOR IT")
                    .contains("Fecha:")
                    .contains("27/11/2026")
                    .contains("Hora:")
                    .contains("23:25:12")
                    .contains("Motivo:")
                    .contains("N° 4589-2026 en Ciudad Demo Principal.")
                    .contains("sin alteración del registro original.");

            assertAllFontsEmbeddedLiberation(doc);
            assertThat(countImages(doc))
                    .as("Debe contener la imagen PNG de marca de agua diagonal ANULADO")
                    .isGreaterThanOrEqualTo(1);

            // Inspeccion visual real mediante PDFRenderer (150 DPI)
            BufferedImage rendered = new PDFRenderer(doc).renderImageWithDPI(0, 150f);
            assertThat(countRedBannerPixels(rendered, 0, 140, 0, rendered.getWidth() / 2))
                    .as("La franja superior DOCUMENTO ANULADO (#B91C1C) debe renderizarse visiblemente")
                    .isGreaterThan(5_000);
            assertThat(countWatermarkTintPixels(rendered, 300, 1300))
                    .as("La marca de agua diagonal ANULADO debe ser visible en el cuerpo de la pagina")
                    .isGreaterThan(5_000);
        }
    }

    @Test
    void invalidNumbersAndNonExistentEgresosShouldReturnRfc9457WithoutLeakage() throws Exception {
        insertUser("001", "ADMINISTRADOR IT", RoleCode.ADMIN, true, false);
        SessionClient admin = login("001", TEST_PASSWORD);

        for (String invalidPath : List.of(
                "/api/v1/egresos/0/pdf",
                "/api/v1/egresos/-5/pdf",
                "/api/v1/egresos/abc/pdf")) {
            HttpResponse<byte[]> resp = getBytes(admin, invalidPath);
            assertThat(resp.statusCode()).isEqualTo(400);
            assertThat(resp.headers().firstValue(HttpHeaders.CONTENT_TYPE).orElse(""))
                    .contains(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            assertNoInternalLeakage(resp.body());
        }

        HttpResponse<byte[]> notFound = getBytes(admin, "/api/v1/egresos/999999/pdf");
        assertThat(notFound.statusCode()).isEqualTo(404);
        assertThat(notFound.headers().firstValue(HttpHeaders.CONTENT_TYPE).orElse(""))
                .contains(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(new String(notFound.body(), StandardCharsets.UTF_8)).contains("resource-not-found");
        assertNoInternalLeakage(notFound.body());

        HttpResponse<byte[]> traversal = getBytes(admin, "/api/v1/egresos/..%2Fetc%2Fpasswd/pdf");
        assertThat(traversal.statusCode()).isIn(400, 404);
        assertNoInternalLeakage(traversal.body());
    }

    @Test
    void concurrentPdfRequestsShouldSucceedDeterministicallyForActiveAndAnnulledReceipts() throws Exception {
        insertUser("001", "ADMINISTRADOR IT", RoleCode.ADMIN, true, false);
        insertUser("002", "CONTADOR IT", RoleCode.ACCOUNTANT, true, false);
        insertUser("003", "VENDEDOR IT", RoleCode.SELLER, true, false);

        SessionClient admin = login("001", TEST_PASSWORD);
        SessionClient accountant = login("002", TEST_PASSWORD);
        SessionClient seller = login("003", TEST_PASSWORD);

        long activeNumero = createEgreso(seller, "CONCURRENCIA ACTIVO", new BigDecimal("2500.00"), "CONCEPTO ACTIVO");
        long annulledNumero = createEgreso(seller, "CONCURRENCIA ANULADO", new BigDecimal("3500.00"), "CONCEPTO ANULADO");
        annulEgreso(admin, annulledNumero, "Anulación para prueba de concurrencia PDF.");

        int threadCount = 12;
        List<SessionClient> clients = List.of(admin, accountant, seller);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        try {
            List<Future<ConcurrentPdfOutcome>> futures = new ArrayList<>();
            for (int i = 0; i < threadCount; i++) {
                final int index = i;
                final boolean requestAnnulled = (i % 2 == 1);
                final long targetNumero = requestAnnulled ? annulledNumero : activeNumero;
                final SessionClient client = clients.get(index % clients.size());
                Callable<ConcurrentPdfOutcome> task = () -> {
                    ready.countDown();
                    start.await();
                    HttpResponse<byte[]> resp = getBytes(client, "/api/v1/egresos/" + targetNumero + "/pdf");
                    return new ConcurrentPdfOutcome(requestAnnulled, resp.statusCode(), resp.body());
                };
                futures.add(executor.submit(task));
            }

            ready.await();
            start.countDown();

            for (Future<ConcurrentPdfOutcome> future : futures) {
                ConcurrentPdfOutcome outcome = future.get();
                assertThat(outcome.status()).isEqualTo(200);
                assertValidPdfHeader(outcome.body());
                try (PDDocument doc = Loader.loadPDF(outcome.body())) {
                    assertThat(doc.getNumberOfPages()).isEqualTo(1);
                    String text = new PDFTextStripper().getText(doc);
                    if (outcome.annulled()) {
                        assertThat(text).contains("DOCUMENTO ANULADO").contains("INFORMACIÓN DE ANULACIÓN");
                        assertThat(countImages(doc)).isGreaterThanOrEqualTo(1);
                    } else {
                        assertThat(text).doesNotContain("DOCUMENTO ANULADO");
                        assertThat(countImages(doc)).isZero();
                    }
                    assertAllFontsEmbeddedLiberation(doc);
                }
            }
        } finally {
            executor.shutdownNow();
        }
    }

    private record ConcurrentPdfOutcome(boolean annulled, int status, byte[] body) {}

    private record SessionClient(HttpClient httpClient, CookieManager cookieManager) {}

    private void insertUser(
            String codigo, String nombre, RoleCode roleCode, boolean activo, boolean mustChangePassword) {
        String passwordHash = passwordEncoder.encode(TEST_PASSWORD);
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        tx.executeWithoutResult(status -> {
            userAccountPort.insertBootstrapAdminIfAbsent(codigo, nombre, passwordHash, roleCode.getAuthority());
            jdbcTemplate.update(
                    "UPDATE usuarios SET activo = ?, must_change_password = ? WHERE codigo = ?",
                    activo, mustChangePassword, codigo);
        });
    }

    private SessionClient login(String codigo, String password) throws Exception {
        CookieManager cookieManager = new CookieManager();
        cookieManager.setCookiePolicy(CookiePolicy.ACCEPT_ALL);
        HttpClient client = HttpClient.newBuilder().cookieHandler(cookieManager).build();

        HttpResponse<String> csrfResp = client.send(
                HttpRequest.newBuilder(uri("/api/v1/auth/csrf")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(csrfResp.statusCode()).isEqualTo(204);

        String xsrf = extractXsrfToken(cookieManager);
        String body = jsonMapper.writeValueAsString(java.util.Map.of("codigo", codigo, "password", password));
        HttpResponse<String> loginResp = client.send(
                HttpRequest.newBuilder(uri("/api/v1/auth/login"))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .header("X-XSRF-TOKEN", xsrf)
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(loginResp.statusCode()).isEqualTo(200);
        return new SessionClient(client, cookieManager);
    }

    private long createEgreso(SessionClient client, String nombre, BigDecimal valor, String concepto)
            throws Exception {
        String xsrf = refreshXsrf(client);
        String body = jsonMapper.writeValueAsString(java.util.Map.of(
                "nombre", nombre,
                "valor", valor,
                "concepto", concepto));
        HttpResponse<String> resp = client.httpClient().send(
                HttpRequest.newBuilder(uri("/api/v1/egresos"))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .header("X-XSRF-TOKEN", xsrf)
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(resp.statusCode()).isEqualTo(201);
        JsonNode json = jsonMapper.readTree(resp.body());
        return json.get("numero").asLong();
    }

    private void annulEgreso(SessionClient admin, long numero, String motivo) throws Exception {
        String xsrf = refreshXsrf(admin);
        String body = jsonMapper.writeValueAsString(java.util.Map.of("motivo", motivo));
        HttpResponse<String> resp = admin.httpClient().send(
                HttpRequest.newBuilder(uri("/api/v1/egresos/" + numero + "/anular"))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .header("X-XSRF-TOKEN", xsrf)
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(resp.statusCode()).isEqualTo(200);
    }

    private HttpResponse<String> postJsonWithoutCsrf(SessionClient client, String path, String json)
            throws Exception {
        return client.httpClient().send(
                HttpRequest.newBuilder(uri(path))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .POST(HttpRequest.BodyPublishers.ofString(json))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<byte[]> getBytes(SessionClient client, String path) throws Exception {
        return client.httpClient().send(
                HttpRequest.newBuilder(uri(path)).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
    }

    private String refreshXsrf(SessionClient client) throws Exception {
        HttpResponse<String> resp = client.httpClient().send(
                HttpRequest.newBuilder(uri("/api/v1/auth/csrf")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(resp.statusCode()).isEqualTo(204);
        return extractXsrfToken(client.cookieManager());
    }

    private static String extractXsrfToken(CookieManager cookieManager) {
        return cookieManager.getCookieStore().getCookies().stream()
                .filter(c -> "XSRF-TOKEN".equals(c.getName()))
                .map(HttpCookie::getValue)
                .findFirst()
                .orElseThrow(() -> new AssertionError("No se encontró cookie XSRF-TOKEN"));
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static void assertValidPdfHeader(byte[] pdfBytes) {
        assertThat(pdfBytes).isNotNull();
        assertThat(pdfBytes.length).isGreaterThan(500);
        assertThat(new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }

    private static void assertNoInternalLeakage(byte[] body) {
        String text = new String(body, StandardCharsets.UTF_8);
        assertThat(text)
                .doesNotContain("JRException")
                .doesNotContain("org.springframework")
                .doesNotContain("SQLSTATE")
                .doesNotContain("SELECT ");
    }

    private static void assertAllFontsEmbeddedLiberation(PDDocument doc) throws Exception {
        List<String> fontNames = new ArrayList<>();
        for (PDPage page : doc.getPages()) {
            PDResources resources = page.getResources();
            for (COSName fontKey : resources.getFontNames()) {
                PDFont font = resources.getFont(fontKey);
                assertThat(font).isNotNull();
                fontNames.add(font.getName());
                assertThat(font.isEmbedded()).isTrue();
                assertThat(font.getName()).contains("LiberationSans").doesNotContain("Helvetica");
            }
        }
        assertThat(fontNames)
                .anyMatch(name -> name.contains("LiberationSans-"))
                .anyMatch(name -> name.contains("LiberationSansNarrow"));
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

    private static int countDarkPixels(BufferedImage img, int yStart, int yEnd) {
        int count = 0;
        for (int y = yStart; y < Math.min(yEnd, img.getHeight()); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                Color c = new Color(img.getRGB(x, y));
                if (c.getRed() < 80 && c.getGreen() < 80 && c.getBlue() < 80) {
                    count++;
                }
            }
        }
        return count;
    }

    private static int countRedBannerPixels(BufferedImage img, int yStart, int yEnd, int xStart, int xEnd) {
        int count = 0;
        for (int y = yStart; y < Math.min(yEnd, img.getHeight()); y++) {
            for (int x = xStart; x < Math.min(xEnd, img.getWidth()); x++) {
                Color c = new Color(img.getRGB(x, y));
                // #B91C1C -> R~185, G~28, B~28
                if (c.getRed() > 150 && c.getGreen() < 60 && c.getBlue() < 60) {
                    count++;
                }
            }
        }
        return count;
    }

    private static int countWatermarkTintPixels(BufferedImage img, int yStart, int yEnd) {
        int count = 0;
        for (int y = yStart; y < Math.min(yEnd, img.getHeight()); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                Color c = new Color(img.getRGB(x, y));
                // Tinte rojizo translúcido sobre fondo blanco (R > 235, G y B notablemente menores que R)
                if (c.getRed() > 235 && (c.getRed() - c.getGreen()) >= 15 && (c.getRed() - c.getBlue()) >= 15) {
                    count++;
                }
            }
        }
        return count;
    }
}
