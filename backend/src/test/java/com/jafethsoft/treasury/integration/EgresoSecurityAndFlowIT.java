package com.jafethsoft.treasury.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.jafethsoft.auth.application.LoginRateLimitService;
import com.jafethsoft.auth.domain.AuthUserAccount;
import com.jafethsoft.auth.domain.RoleCode;
import com.jafethsoft.auth.domain.UserAccountPort;
import com.jafethsoft.auth.integration.MutableTestClock;
import com.jafethsoft.shared.config.TimeConfig;
import com.jafethsoft.shared.infrastructure.flyway.SafeTestFlywayCleanGuard;
import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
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
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pruebas de integracion end-to-end contra Tomcat 11 ({@code RANDOM_PORT}) y PostgreSQL 16.3
 * ({@code jafethsoft_test}) para el modulo {@code treasury} (E4.3):
 * matriz RBAC completa ({@code TC-RBAC-01..04}), guardia {@code must_change_password} y expulsion
 * inmediata por {@code activo=false} ({@code QA-E4-06}), inmutabilidad estructural y auditoria
 * de anulacion ({@code TC-IMM-01..05}), precision monetaria {@code NUMERIC(14,2)} + {@code HALF_UP}
 * ({@code TC-MON-01..02}), bordes de medianoche {@code America/Bogota} ({@code TC-MON-03}),
 * CSRF obligatorio, SQLi/LIKE escape, XSS literal e higiene RFC 9457 ({@code TC-SEC-01/02/03/07}).
 *
 * <p>No usa mocks, {@code @Transactional} de prueba ni {@code Thread.sleep}.</p>
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.hikari.maximum-pool-size=5",
                "spring.datasource.hikari.minimum-idle=1"
        })
@ActiveProfiles("test")
@Import(MutableTestClock.TestClockConfig.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class EgresoSecurityAndFlowIT {

    private static final String INITIAL_PASSWORD = "ClaveSeguraE43#2026!";
    private static final String UPDATED_PASSWORD = "ClaveRotadaE43#2026!";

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
    private final JsonMapper jsonMapper = JsonMapper.builder()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .build();

    @Autowired
    EgresoSecurityAndFlowIT(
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
    void shouldEnforceFullRbacMatrixMustChangePasswordAndInactiveUserEviction() throws Exception {
        insertUser("001", "ADMINISTRADOR PRINCIPAL", RoleCode.ADMIN, true, false);
        insertUser("002", "CONTADOR DEMO", RoleCode.ACCOUNTANT, true, false);
        AuthUserAccount sellerAccount = insertUser("003", "VENDEDOR DEMO", RoleCode.SELLER, true, false);
        insertUser("004", "ADMIN CAMBIO CLAVE", RoleCode.ADMIN, true, true);

        String validCreateJson = createEgresoJson("PAPELERIA CENTRAL", "25000.00", "Compra de resmas", 1L);
        String validAnnulJson = "{\"motivo\":\"Error de digitacion verificado\"}";

        // 1) Anonimo -> 401 RFC 9457 en los 5 endpoints (con CSRF valido en los POST)
        CookieManager anonCookies = newCookieManager();
        HttpClient anonClient = newClient(anonCookies);
        HttpResponse<String> csrfResp = sendGet(anonClient, "/api/v1/auth/csrf");
        assertThat(csrfResp.statusCode()).isEqualTo(204);
        String anonCsrf = findCookieValue(anonCookies, "XSRF-TOKEN");

        assertProblemResponse(
                sendGet(anonClient, "/api/v1/egresos/siguiente-numero-provisional"),
                401, "authentication-failed");
        assertProblemResponse(sendGet(anonClient, "/api/v1/egresos"), 401, "authentication-failed");
        assertProblemResponse(sendGet(anonClient, "/api/v1/egresos/1"), 401, "authentication-failed");
        assertProblemResponse(
                sendPostJson(anonClient, "/api/v1/egresos", validCreateJson, anonCsrf),
                401, "authentication-failed");
        assertProblemResponse(
                sendPostJson(anonClient, "/api/v1/egresos/1/anular", validAnnulJson, anonCsrf),
                401, "authentication-failed");

        // 2) 03 VENDEDOR -> 200 en 3 GET, 201 + Location + no-store en POST /egresos, 403 en POST /anular
        SessionHandle seller = loginFreshSession("003", INITIAL_PASSWORD);
        SessionHandle sellerForPostEviction = loginFreshSession("003", INITIAL_PASSWORD);

        assertThat(sendGet(seller.client(), "/api/v1/egresos/siguiente-numero-provisional").statusCode())
                .isEqualTo(200);
        HttpResponse<String> sellerCreated = sendPostJson(
                seller.client(), "/api/v1/egresos", validCreateJson, seller.csrfToken());
        assertThat(sellerCreated.statusCode()).isEqualTo(201);
        assertThat(sellerCreated.headers().firstValue(HttpHeaders.LOCATION))
                .contains("/api/v1/egresos/1");
        assertThat(sellerCreated.headers().firstValue(HttpHeaders.CACHE_CONTROL).orElse(""))
                .contains("no-store");

        assertThat(sendGet(seller.client(), "/api/v1/egresos").statusCode()).isEqualTo(200);
        assertThat(sendGet(seller.client(), "/api/v1/egresos/1").statusCode()).isEqualTo(200);
        assertProblemResponse(
                sendPostJson(seller.client(), "/api/v1/egresos/1/anular", validAnnulJson, seller.csrfToken()),
                403, "access-denied");

        // 3) 02 CONTADOR -> 200 en los 3 GET, 403 en POST /egresos y POST /anular
        SessionHandle accountant = loginFreshSession("002", INITIAL_PASSWORD);
        assertThat(sendGet(accountant.client(), "/api/v1/egresos/siguiente-numero-provisional").statusCode())
                .isEqualTo(200);
        assertThat(sendGet(accountant.client(), "/api/v1/egresos").statusCode()).isEqualTo(200);
        assertThat(sendGet(accountant.client(), "/api/v1/egresos/1").statusCode()).isEqualTo(200);
        assertProblemResponse(
                sendPostJson(accountant.client(), "/api/v1/egresos", validCreateJson, accountant.csrfToken()),
                403, "access-denied");
        assertProblemResponse(
                sendPostJson(accountant.client(), "/api/v1/egresos/1/anular", validAnnulJson, accountant.csrfToken()),
                403, "access-denied");

        // 4) 01 ADMINISTRADOR -> 200 en 3 GET, 201 en POST /egresos, 200 en POST /anular
        SessionHandle admin = loginFreshSession("001", INITIAL_PASSWORD);
        assertThat(sendGet(admin.client(), "/api/v1/egresos/siguiente-numero-provisional").statusCode())
                .isEqualTo(200);
        assertThat(sendGet(admin.client(), "/api/v1/egresos").statusCode()).isEqualTo(200);
        assertThat(sendGet(admin.client(), "/api/v1/egresos/1").statusCode()).isEqualTo(200);

        HttpResponse<String> adminCreated = sendPostJson(
                admin.client(),
                "/api/v1/egresos",
                createEgresoJson("FERRETERIA ADMIN", "18000.00", "Compra de herramientas", 2L),
                admin.csrfToken());
        assertThat(adminCreated.statusCode()).isEqualTo(201);
        assertThat(adminCreated.headers().firstValue(HttpHeaders.LOCATION)).contains("/api/v1/egresos/2");

        HttpResponse<String> adminAnnulled = sendPostJson(
                admin.client(), "/api/v1/egresos/1/anular", validAnnulJson, admin.csrfToken());
        assertThat(adminAnnulled.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(adminAnnulled.body()).get("estado").asString()).isEqualTo("ANULADO");

        // 5) ADMIN con must_change_password = true -> 403 password-change-required en los 5 endpoints
        SessionHandle mustChangeAdmin = loginFreshSession("004", INITIAL_PASSWORD);
        assertProblemResponse(
                sendGet(mustChangeAdmin.client(), "/api/v1/egresos/siguiente-numero-provisional"),
                403, "password-change-required");
        assertProblemResponse(
                sendGet(mustChangeAdmin.client(), "/api/v1/egresos"),
                403, "password-change-required");
        assertProblemResponse(
                sendGet(mustChangeAdmin.client(), "/api/v1/egresos/2"),
                403, "password-change-required");
        assertProblemResponse(
                sendPostJson(mustChangeAdmin.client(), "/api/v1/egresos", validCreateJson, mustChangeAdmin.csrfToken()),
                403, "password-change-required");
        assertProblemResponse(
                sendPostJson(mustChangeAdmin.client(), "/api/v1/egresos/2/anular", validAnnulJson, mustChangeAdmin.csrfToken()),
                403, "password-change-required");

        String changePasswordBody = "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}"
                .formatted(INITIAL_PASSWORD, UPDATED_PASSWORD);
        HttpResponse<String> changedResp = sendPostJson(
                mustChangeAdmin.client(), "/api/v1/auth/change-password", changePasswordBody, mustChangeAdmin.csrfToken());
        assertThat(changedResp.statusCode()).isEqualTo(204);
        assertThat(sendGet(mustChangeAdmin.client(), "/api/v1/egresos").statusCode()).isEqualTo(200);

        // 6) QA-E4-06: desactivacion real (activo = FALSE) expulsa inmediatamente en GET y POST /api/v1/egresos
        assertThat(sendGet(sellerForPostEviction.client(), "/api/v1/egresos").statusCode()).isEqualTo(200);
        jdbcTemplate.update("UPDATE usuarios SET activo = FALSE WHERE id = ?", sellerAccount.id());

        HttpResponse<String> evictedGet = sendGet(seller.client(), "/api/v1/egresos");
        assertProblemResponse(evictedGet, 401, "authentication-failed");
        assertThat(evictedGet.headers().allValues(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).startsWith("JSESSIONID=").contains("Max-Age=0"));

        // La segunda sesion del mismo usuario ya fue revocada en el acto por revokeAllSessions
        HttpResponse<String> evictedSecondSessionPost = sendPostJson(
                sellerForPostEviction.client(),
                "/api/v1/egresos",
                validCreateJson,
                sellerForPostEviction.csrfToken());
        assertProblemResponse(evictedSecondSessionPost, 401, "authentication-failed");

        // Vendedor independiente (005) cuya primera peticion post-desactivacion es POST /api/v1/egresos -> 401 + Max-Age=0
        AuthUserAccount sellerPostOnlyAccount = insertUser("005", "VENDEDOR EVICTION POST", RoleCode.SELLER, true, false);
        SessionHandle sellerForDirectPostEviction = loginFreshSession("005", INITIAL_PASSWORD);
        assertThat(sendGet(sellerForDirectPostEviction.client(), "/api/v1/egresos").statusCode()).isEqualTo(200);
        jdbcTemplate.update("UPDATE usuarios SET activo = FALSE WHERE id = ?", sellerPostOnlyAccount.id());

        HttpResponse<String> directEvictedPost = sendPostJson(
                sellerForDirectPostEviction.client(),
                "/api/v1/egresos",
                validCreateJson,
                sellerForDirectPostEviction.csrfToken());
        assertProblemResponse(directEvictedPost, 401, "authentication-failed");
        assertThat(directEvictedPost.headers().allValues(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).startsWith("JSESSIONID=").contains("Max-Age=0"));
    }

    @Test
    void shouldEnforceImmutabilityAuditColumnsAndAnnulmentValidations() throws Exception {
        insertUser("001", "ADMINISTRADOR INMUTABILIDAD", RoleCode.ADMIN, true, false);
        insertUser("003", "VENDEDOR INMUTABILIDAD", RoleCode.SELLER, true, false);

        SessionHandle seller = loginFreshSession("003", INITIAL_PASSWORD);
        SessionHandle admin = loginFreshSession("001", INITIAL_PASSWORD);

        HttpResponse<String> createdResp = sendPostJson(
                seller.client(),
                "/api/v1/egresos",
                createEgresoJson("FERRETERIA EL CONSTRUCTOR", "37500.50", "Compra de cerraduras", 1L),
                seller.csrfToken());
        assertThat(createdResp.statusCode()).isEqualTo(201);
        long numero = jsonMapper.readTree(createdResp.body()).get("numero").asLong();

        // 1) TC-IMM-01: PUT, PATCH, DELETE sobre /api/v1/egresos y /api/v1/egresos/{n} -> 405 + Allow
        for (String method : List.of("PUT", "PATCH", "DELETE")) {
            for (String path : List.of("/api/v1/egresos", "/api/v1/egresos/" + numero)) {
                HttpResponse<String> rejected = sendCustomMethod(admin.client(), method, path, admin.csrfToken());
                assertProblemResponse(rejected, 405, "method-not-allowed");
                assertThat(rejected.headers().firstValue(HttpHeaders.ALLOW)).isPresent();
            }
        }

        // 2) Validaciones de motivo en POST /{numero}/anular (incl. QA-E4-06 "  1234  " sin mocks)
        List<String> invalidMotivoPayloads = List.of(
                "{\"motivo\":\"\"}",
                "{\"motivo\":\"     \"}",
                "{\"motivo\":\"1234\"}",
                "{\"motivo\":\"  1234  \"}",
                "{\"motivo\":\"" + "M".repeat(501) + "\"}",
                "{\"motivo\":\"Motivo\\ncon salto\"}",
                "{\"motivo\":\"Motivo\\u0000nulo\"}");
        for (String payload : invalidMotivoPayloads) {
            assertProblemResponse(
                    sendPostJson(admin.client(), "/api/v1/egresos/" + numero + "/anular", payload, admin.csrfToken()),
                    400, "validation-error");
        }

        // 3) 404 inexistente y 400 numero=0
        assertProblemResponse(
                sendPostJson(admin.client(), "/api/v1/egresos/999999/anular",
                        "{\"motivo\":\"Egreso que no existe\"}", admin.csrfToken()),
                404, "resource-not-found");
        assertProblemResponse(
                sendPostJson(admin.client(), "/api/v1/egresos/0/anular",
                        "{\"motivo\":\"Numero cero invalido\"}", admin.csrfToken()),
                400, "validation-error");

        // 4) Snapshot directo de los 9 campos originales en PostgreSQL ANTES de anular
        CajaMenorOriginalSnapshot before = fetchOriginalSnapshot(numero);

        mutableTestClock.advance(Duration.ofMinutes(5));
        HttpResponse<String> annulResp = sendPostJson(
                admin.client(),
                "/api/v1/egresos/" + numero + "/anular",
                "{\"motivo\":\"  Error en el concepto registrado  \"}",
                admin.csrfToken());
        assertThat(annulResp.statusCode()).isEqualTo(200);
        assertThat(annulResp.headers().firstValue(HttpHeaders.CACHE_CONTROL).orElse("")).contains("no-store");

        JsonNode annulJson = jsonMapper.readTree(annulResp.body());
        assertThat(annulJson.get("estado").asString()).isEqualTo("ANULADO");
        assertThat(annulJson.path("anulacion").path("anuladoPor").path("codigo").asString()).isEqualTo("001");
        assertThat(annulJson.path("anulacion").path("anuladoPor").path("nombre").asString())
                .isEqualTo("ADMINISTRADOR INMUTABILIDAD");
        assertThat(annulJson.path("anulacion").path("anuladoEn").asString()).endsWith("-05:00");
        assertThat(annulJson.path("anulacion").path("motivo").asString()).isEqualTo("Error en el concepto registrado");

        // Verificar 100 % conservacion de los 9 campos originales + auditoria de anulacion en BD
        CajaMenorOriginalSnapshot after = fetchOriginalSnapshot(numero);
        assertThat(after).isEqualTo(before);

        CajaMenorAuditRow auditRow = fetchAuditRow(numero);
        assertThat(auditRow.estado()).isEqualTo("ANULADO");
        assertThat(auditRow.anuladoPor()).isNotNull();
        assertThat(auditRow.anuladoEn()).isNotNull();
        assertThat(auditRow.anuladoEn().toInstant()).isAfterOrEqualTo(before.createdAt().toInstant());
        assertThat(auditRow.motivoAnulacion()).isEqualTo("Error en el concepto registrado");

        // 5) Re-anulacion secuencial -> 409 Conflict preservando intacta la auditoria original
        assertProblemResponse(
                sendPostJson(admin.client(), "/api/v1/egresos/" + numero + "/anular",
                        "{\"motivo\":\"Segundo intento no permitido\"}", admin.csrfToken()),
                409, "business-conflict");
        assertThat(fetchAuditRow(numero)).isEqualTo(auditRow);
    }

    @Test
    void shouldEnforceMonetaryBoundariesNumericPrecisionHalfUpAndNumberToWords() throws Exception {
        insertUser("003", "VENDEDOR MONEDA", RoleCode.SELLER, true, false);
        SessionHandle seller = loginFreshSession("003", INITIAL_PASSWORD);

        // Rechazos 400 validation-error en POST /api/v1/egresos
        List<String> invalidPayloads = List.of(
                createEgresoJson("BENEF", "-100.00", "Negativo", null),
                createEgresoJson("BENEF", "0.00", "Cero", null),
                createEgresoJson("BENEF", "999", "Bajo minimo entero", null),
                createEgresoJson("BENEF", "999.99", "Bajo minimo decimal", null),
                createEgresoJson("BENEF", "1500.555", "Tres decimales", null),
                createEgresoJson("BENEF", "1000000000000.00", "Sobre maximo", null),
                createEgresoJson("BENEF", "1e50000000", "Anti-DoS SEC-E4-01", null),
                "{\"nombre\":\"   \",\"valor\":1500.00,\"concepto\":\"Concepto\"}",
                "{\"nombre\":\"\\u3000\",\"valor\":1500.00,\"concepto\":\"Concepto\"}",
                "{\"nombre\":\"Nombre\\u0000nulo\",\"valor\":1500.00,\"concepto\":\"Concepto\"}",
                "{\"nombre\":\"Beneficiario\",\"valor\":1500.00,\"concepto\":\"   \"}",
                "{\"nombre\":\"Beneficiario\",\"valor\":1500.00,\"concepto\":\"Concepto\\nmalo\"}");

        for (String payload : invalidPayloads) {
            assertProblemResponse(
                    sendPostJson(seller.client(), "/api/v1/egresos", payload, seller.csrfToken()),
                    400, "validation-error");
        }

        // JSON mal formado -> 400 malformed-request
        assertProblemResponse(
                sendPostJson(seller.client(), "/api/v1/egresos", "{json-invalido", seller.csrfToken()),
                400, "malformed-request");

        // Casos validos (TC-MON-01..02): 1000.00, 1000.01, 1500.49, 1500.50, 1002.50 (HALF_UP != HALF_EVEN)
        List<MonetaryExpectation> expectations = List.of(
                new MonetaryExpectation("1000.00", 1000L, "$ 1.000", "MIL PESOS M/L"),
                new MonetaryExpectation("1000.01", 1000L, "$ 1.000", "MIL PESOS M/L"),
                new MonetaryExpectation("1500.49", 1500L, "$ 1.500", "MIL QUINIENTOS PESOS M/L"),
                new MonetaryExpectation("1500.50", 1501L, "$ 1.501", "MIL QUINIENTOS UN PESOS M/L"),
                new MonetaryExpectation("1002.50", 1003L, "$ 1.003", "MIL TRES PESOS M/L"));

        for (MonetaryExpectation exp : expectations) {
            HttpResponse<String> resp = sendPostJson(
                    seller.client(),
                    "/api/v1/egresos",
                    createEgresoJson("BENEFICIARIO " + exp.exactValor(), exp.exactValor(), "Prueba precision", null),
                    seller.csrfToken());
            assertThat(resp.statusCode()).isEqualTo(201);
            assertThat(resp.body()).contains("\"valor\":" + exp.exactValor());

            JsonNode node = jsonMapper.readTree(resp.body());
            long numero = node.get("numero").asLong();
            assertThat(node.get("valor").decimalValue()).isEqualTo(new BigDecimal(exp.exactValor()));
            assertThat(node.get("valorVisual").asLong()).isEqualTo(exp.valorVisual());
            assertThat(node.get("valorFormateado").asString()).isEqualTo(exp.valorFormateado());
            assertThat(node.get("letras").asString()).isEqualTo(exp.letras());

            BigDecimal storedInDb = jdbcTemplate.queryForObject(
                    "SELECT valor FROM caja_menor WHERE numero = ?",
                    BigDecimal.class,
                    numero);
            assertThat(storedInDb).isNotNull();
            assertThat(storedInDb.scale()).isEqualTo(2);
            assertThat(storedInDb.toPlainString()).isEqualTo(exp.exactValor());
        }
    }

    @Test
    void shouldFilterByBogotaMidnightBoundariesPaginationSortWhitelistAndActiveTotals() throws Exception {
        Instant savedInstant = mutableTestClock.instant();
        try {
            // 2026-11-28T04:30:00Z == 2026-11-27T23:30:00-05:00 en America/Bogota
            mutableTestClock.setInstant(Instant.parse("2026-11-28T04:30:00Z"));
            loginRateLimitService.clear();

            insertUser("001", "ADMIN FILTROS", RoleCode.ADMIN, true, false);
            insertUser("003", "VENDEDOR FILTROS", RoleCode.SELLER, true, false);
            SessionHandle seller = loginFreshSession("003", INITIAL_PASSWORD);
            SessionHandle admin = loginFreshSession("001", INITIAL_PASSWORD);

            // Egreso A (2000.50, ACTIVO) y Egreso B (3000.50, ANULADO) el 27 nov 23:30-05:00
            HttpResponse<String> respA = sendPostJson(
                    seller.client(), "/api/v1/egresos",
                    createEgresoJson("BENEFICIARIO A", "2000.50", "Egreso A nocturno", null),
                    seller.csrfToken());
            assertThat(respA.statusCode()).isEqualTo(201);
            long numA = jsonMapper.readTree(respA.body()).get("numero").asLong();

            HttpResponse<String> respB = sendPostJson(
                    seller.client(), "/api/v1/egresos",
                    createEgresoJson("BENEFICIARIO B", "3000.50", "Egreso B anulado", null),
                    seller.csrfToken());
            assertThat(respB.statusCode()).isEqualTo(201);
            long numB = jsonMapper.readTree(respB.body()).get("numero").asLong();

            assertThat(sendPostJson(
                    admin.client(), "/api/v1/egresos/" + numB + "/anular",
                    "{\"motivo\":\"Anulado en el mismo dia\"}", admin.csrfToken()).statusCode()).isEqualTo(200);

            // Avanzar +45m en dos pasos (+25m + ping /me + 20m) para no superar idle 30m -> 28 nov 00:15-05:00
            mutableTestClock.advance(Duration.ofMinutes(25));
            assertThat(sendGet(seller.client(), "/api/v1/auth/me").statusCode()).isEqualTo(200);
            assertThat(sendGet(admin.client(), "/api/v1/auth/me").statusCode()).isEqualTo(200);
            mutableTestClock.advance(Duration.ofMinutes(20));

            HttpResponse<String> respC = sendPostJson(
                    seller.client(), "/api/v1/egresos",
                    createEgresoJson("BENEFICIARIO C", "4000.40", "Egreso C madrugada dia 28", null),
                    seller.csrfToken());
            assertThat(respC.statusCode()).isEqualTo(201);
            long numC = jsonMapper.readTree(respC.body()).get("numero").asLong();

            // 1) Filtro dia 27 nov -> exactamente A y B (23:30-05:00), NO C; total activo = 2000.50 -> 2001 "$ 2.001"
            HttpResponse<String> nov27Resp = sendGet(
                    admin.client(), "/api/v1/egresos?fechaDesde=2026-11-27&fechaHasta=2026-11-27");
            assertThat(nov27Resp.statusCode()).isEqualTo(200);
            JsonNode nov27 = jsonMapper.readTree(nov27Resp.body());
            assertThat(nov27.get("totalElements").asLong()).isEqualTo(2L);
            assertThat(extractNumeros(nov27)).containsExactly(numB, numA);
            assertThat(nov27.get("content").get(0).get("fecha").asString())
                    .contains("2026-11-27T23:30:")
                    .endsWith("-05:00");
            assertThat(nov27.get("totalValorActivoVisual").asLong()).isEqualTo(2001L);
            assertThat(nov27.get("totalValorActivoFormateado").asString()).isEqualTo("$ 2.001");

            // 2) Filtro dia 28 nov -> unicamente C (00:15:00-05:00), total activo = 4000.40 -> 4000 "$ 4.000"
            HttpResponse<String> nov28Resp = sendGet(
                    admin.client(), "/api/v1/egresos?fechaDesde=2026-11-28&fechaHasta=2026-11-28");
            assertThat(nov28Resp.statusCode()).isEqualTo(200);
            JsonNode nov28 = jsonMapper.readTree(nov28Resp.body());
            assertThat(nov28.get("totalElements").asLong()).isEqualTo(1L);
            assertThat(extractNumeros(nov28)).containsExactly(numC);
            assertThat(nov28.get("content").get(0).get("fecha").asString())
                    .contains("2026-11-28T00:15:00")
                    .endsWith("-05:00");
            assertThat(nov28.get("totalValorActivoVisual").asLong()).isEqualTo(4000L);
            assertThat(nov28.get("totalValorActivoFormateado").asString()).isEqualTo("$ 4.000");

            // 3) estado=ACTIVO, estado=ANULADO, numero exacto
            JsonNode onlyActive = jsonMapper.readTree(
                    sendGet(admin.client(), "/api/v1/egresos?estado=ACTIVO").body());
            assertThat(extractNumeros(onlyActive)).containsExactly(numC, numA);
            assertThat(onlyActive.get("totalValorActivoVisual").asLong()).isEqualTo(6001L);
            assertThat(onlyActive.get("totalValorActivoFormateado").asString()).isEqualTo("$ 6.001");

            JsonNode onlyAnnulled = jsonMapper.readTree(
                    sendGet(admin.client(), "/api/v1/egresos?estado=ANULADO").body());
            assertThat(extractNumeros(onlyAnnulled)).containsExactly(numB);
            assertThat(onlyAnnulled.get("totalValorActivoVisual").asLong()).isZero();
            assertThat(onlyAnnulled.get("totalValorActivoFormateado").asString()).isEqualTo("$ 0");

            JsonNode byNumero = jsonMapper.readTree(
                    sendGet(admin.client(), "/api/v1/egresos?numero=" + numA).body());
            assertThat(extractNumeros(byNumero)).containsExactly(numA);

            // 4) Los 6 ordenamientos de la whitelist
            assertThat(extractNumeros(jsonMapper.readTree(
                    sendGet(admin.client(), "/api/v1/egresos?sort=numero,desc").body())))
                    .containsExactly(numC, numB, numA);
            assertThat(extractNumeros(jsonMapper.readTree(
                    sendGet(admin.client(), "/api/v1/egresos?sort=numero,asc").body())))
                    .containsExactly(numA, numB, numC);
            assertThat(extractNumeros(jsonMapper.readTree(
                    sendGet(admin.client(), "/api/v1/egresos?sort=fecha,desc").body())))
                    .containsExactly(numC, numB, numA);
            assertThat(extractNumeros(jsonMapper.readTree(
                    sendGet(admin.client(), "/api/v1/egresos?sort=fecha,asc").body())))
                    .containsExactly(numB, numA, numC);
            assertThat(extractNumeros(jsonMapper.readTree(
                    sendGet(admin.client(), "/api/v1/egresos?sort=valor,desc").body())))
                    .containsExactly(numC, numB, numA);
            assertThat(extractNumeros(jsonMapper.readTree(
                    sendGet(admin.client(), "/api/v1/egresos?sort=valor,asc").body())))
                    .containsExactly(numA, numB, numC);

            // 5) Paginacion determinista (size=1 -> totalPages=3)
            JsonNode page0 = jsonMapper.readTree(
                    sendGet(admin.client(), "/api/v1/egresos?page=0&size=1&sort=numero,desc").body());
            JsonNode page1 = jsonMapper.readTree(
                    sendGet(admin.client(), "/api/v1/egresos?page=1&size=1&sort=numero,desc").body());
            assertThat(page0.get("totalPages").asInt()).isEqualTo(3);
            assertThat(extractNumeros(page0)).containsExactly(numC);
            assertThat(extractNumeros(page1)).containsExactly(numB);

            // 6) Rechazos 400 en parametros de consulta
            for (String badQuery : List.of(
                    "/api/v1/egresos?fechaDesde=2026-11-28&fechaHasta=2026-11-27",
                    "/api/v1/egresos?fechaDesde=1899-12-31",
                    "/api/v1/egresos?fechaHasta=10000-01-01",
                    "/api/v1/egresos?page=-1",
                    "/api/v1/egresos?size=0",
                    "/api/v1/egresos?size=101",
                    "/api/v1/egresos?estado=INVALIDO",
                    "/api/v1/egresos?numero=0")) {
                assertProblemResponse(sendGet(admin.client(), badQuery), 400, "validation-error");
            }
        } finally {
            mutableTestClock.setInstant(savedInstant.plus(Duration.ofMinutes(20)));
            loginRateLimitService.clear();
        }
    }

    @Test
    void shouldEnforceCsrfSqlInjectionLikeWildcardsXssLiteralAndProblemDetailHygiene() throws Exception {
        insertUser("001", "ADMIN SEGURIDAD", RoleCode.ADMIN, true, false);
        SessionHandle admin = loginFreshSession("001", INITIAL_PASSWORD);

        // 1) POST /egresos y POST /{n}/anular sin X-XSRF-TOKEN -> 403 RFC 9457
        HttpResponse<String> createNoCsrf = sendPostJsonWithoutCsrf(
                admin.client(), "/api/v1/egresos",
                createEgresoJson("SIN CSRF", "2000.00", "Debe fallar", null));
        assertProblemResponse(createNoCsrf, 403, "access-denied");

        // Crear egresos con caracteres especiales LIKE, señuelo y payload XSS literal
        HttpResponse<String> specialResp = sendPostJson(
                admin.client(), "/api/v1/egresos",
                "{\"nombre\":\"PROVEEDOR 100%_REAL\\\\TEST\",\"valor\":3000.00,\"concepto\":\"Escape LIKE\"}",
                admin.csrfToken());
        assertThat(specialResp.statusCode()).isEqualTo(201);
        long specialNum = jsonMapper.readTree(specialResp.body()).get("numero").asLong();

        assertThat(sendPostJson(
                admin.client(), "/api/v1/egresos",
                createEgresoJson("PROVEEDOR 1000XREALXTEST", "3000.00", "Senuelo sin especiales", null),
                admin.csrfToken()).statusCode()).isEqualTo(201);

        String xssNombre = "<script>alert('xss')</script>";
        String xssConcepto = "<b>concepto</b>";
        HttpResponse<String> xssResp = sendPostJson(
                admin.client(), "/api/v1/egresos",
                "{\"nombre\":\"<script>alert('xss')</script>\",\"valor\":4000.00,\"concepto\":\"<b>concepto</b>\"}",
                admin.csrfToken());
        assertThat(xssResp.statusCode()).isEqualTo(201);
        long xssNum = jsonMapper.readTree(xssResp.body()).get("numero").asLong();

        HttpResponse<String> annulNoCsrf = sendPostJsonWithoutCsrf(
                admin.client(), "/api/v1/egresos/" + specialNum + "/anular",
                "{\"motivo\":\"Intento sin cabecera CSRF\"}");
        assertProblemResponse(annulNoCsrf, 403, "access-denied");

        // 2) Busqueda LIKE escapando %, _, \ -> devuelve exclusivamente el registro literal
        String encodedLiteral = URLEncoder.encode("100%_REAL\\TEST", StandardCharsets.UTF_8);
        HttpResponse<String> likeResp = sendGet(admin.client(), "/api/v1/egresos?nombre=" + encodedLiteral);
        assertThat(likeResp.statusCode()).isEqualTo(200);
        assertThat(extractNumeros(jsonMapper.readTree(likeResp.body()))).containsExactly(specialNum);

        // 3) SQLi en nombre -> 200 OK con 0 filas; \u0000 (%00) -> 400 validation-error; SQLi en sort -> 400
        String encodedSqli = URLEncoder.encode("' OR 1=1 --", StandardCharsets.UTF_8);
        HttpResponse<String> sqliResp = sendGet(admin.client(), "/api/v1/egresos?nombre=" + encodedSqli);
        assertThat(sqliResp.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(sqliResp.body()).get("totalElements").asLong()).isZero();

        assertProblemResponse(
                sendGet(admin.client(), "/api/v1/egresos?nombre=test%00null"),
                400, "validation-error");

        String encodedSqliSort = URLEncoder.encode("numero;DROP TABLE caja_menor", StandardCharsets.UTF_8);
        assertProblemResponse(
                sendGet(admin.client(), "/api/v1/egresos?sort=" + encodedSqliSort),
                400, "validation-error");

        // 4) XSS almacenado y devuelto literal en JSON con X-Content-Type-Options: nosniff
        HttpResponse<String> xssDetail = sendGet(admin.client(), "/api/v1/egresos/" + xssNum);
        assertThat(xssDetail.statusCode()).isEqualTo(200);
        assertThat(xssDetail.headers().firstValue("X-Content-Type-Options")).contains("nosniff");
        JsonNode xssJson = jsonMapper.readTree(xssDetail.body());
        assertThat(xssJson.get("nombre").asString()).isEqualTo(xssNombre);
        assertThat(xssJson.get("concepto").asString()).isEqualTo(xssConcepto);

        // 5) Higiene RFC 9457 verificada en 404, 405 y 409 (ademas de 400, 401 y 403 ya verificados)
        assertProblemResponse(sendGet(admin.client(), "/api/v1/egresos/999999"), 404, "resource-not-found");
        assertProblemResponse(
                sendCustomMethod(admin.client(), "DELETE", "/api/v1/egresos/" + specialNum, admin.csrfToken()),
                405, "method-not-allowed");

        assertThat(sendPostJson(
                admin.client(), "/api/v1/egresos/" + specialNum + "/anular",
                "{\"motivo\":\"Primera anulacion valida\"}", admin.csrfToken()).statusCode()).isEqualTo(200);
        assertProblemResponse(
                sendPostJson(admin.client(), "/api/v1/egresos/" + specialNum + "/anular",
                        "{\"motivo\":\"Segunda anulacion conflicto\"}", admin.csrfToken()),
                409, "business-conflict");
    }

    private void assertProblemResponse(HttpResponse<String> response, int expectedStatus, String expectedSlug) {
        assertThat(response.statusCode()).isEqualTo(expectedStatus);
        assertThat(response.headers().firstValue(HttpHeaders.CONTENT_TYPE).orElse(""))
                .contains("application/problem+json");
        assertThat(response.headers().firstValue(HttpHeaders.CACHE_CONTROL).orElse(""))
                .contains("no-store");

        String body = response.body();
        assertThat(body)
                .doesNotContain("org.springframework")
                .doesNotContain("java.lang.")
                .doesNotContain("\tat ")
                .doesNotContain("SELECT ")
                .doesNotContain("SQLSTATE");

        JsonNode node = jsonMapper.readTree(body);
        assertThat(node.get("type").asString()).isEqualTo("https://jafethsoft.local/problems/" + expectedSlug);
        assertThat(node.get("status").asInt()).isEqualTo(expectedStatus);
        assertThat(node.get("timestamp").asString()).endsWith("-05:00");
        assertThat(node.get("correlationId").asString()).isNotBlank();
    }

    private List<Long> extractNumeros(JsonNode pageNode) {
        List<Long> numeros = new ArrayList<>();
        for (JsonNode item : pageNode.get("content")) {
            numeros.add(item.get("numero").asLong());
        }
        return numeros;
    }

    private CajaMenorOriginalSnapshot fetchOriginalSnapshot(long numero) {
        return jdbcTemplate.queryForObject(
                """
                SELECT id, numero, nombre, valor, concepto, fecha, letras, created_by, created_at
                FROM caja_menor
                WHERE numero = ?
                """,
                (rs, rowNum) -> new CajaMenorOriginalSnapshot(
                        rs.getLong("id"),
                        rs.getLong("numero"),
                        rs.getString("nombre"),
                        rs.getBigDecimal("valor"),
                        rs.getString("concepto"),
                        rs.getObject("fecha", OffsetDateTime.class)
                                .atZoneSameInstant(TimeConfig.BOGOTA_ZONE).toOffsetDateTime(),
                        rs.getString("letras"),
                        rs.getLong("created_by"),
                        rs.getObject("created_at", OffsetDateTime.class)
                                .atZoneSameInstant(TimeConfig.BOGOTA_ZONE).toOffsetDateTime()),
                numero);
    }

    private CajaMenorAuditRow fetchAuditRow(long numero) {
        return jdbcTemplate.queryForObject(
                """
                SELECT estado, anulado_por, anulado_en, motivo_anulacion
                FROM caja_menor
                WHERE numero = ?
                """,
                (rs, rowNum) -> {
                    OffsetDateTime rawAnuladoEn = rs.getObject("anulado_en", OffsetDateTime.class);
                    return new CajaMenorAuditRow(
                            rs.getString("estado"),
                            rs.getObject("anulado_por", Long.class),
                            rawAnuladoEn != null
                                    ? rawAnuladoEn.atZoneSameInstant(TimeConfig.BOGOTA_ZONE).toOffsetDateTime()
                                    : null,
                            rs.getString("motivo_anulacion"));
                },
                numero);
    }

    private SessionHandle loginFreshSession(String codigo, String password) throws Exception {
        CookieManager cookieManager = newCookieManager();
        HttpClient client = newClient(cookieManager);
        HttpResponse<String> csrfResp = sendGet(client, "/api/v1/auth/csrf");
        assertThat(csrfResp.statusCode()).isEqualTo(204);
        String csrf = findCookieValue(cookieManager, "XSRF-TOKEN");

        String body = "{\"codigo\":\"%s\",\"password\":\"%s\"}".formatted(codigo, password);
        HttpResponse<String> loginResp = sendPostJson(client, "/api/v1/auth/login", body, csrf);
        assertThat(loginResp.statusCode()).isEqualTo(200);
        return new SessionHandle(client, cookieManager);
    }

    private AuthUserAccount insertUser(
            String codigo,
            String nombre,
            RoleCode role,
            boolean activo,
            boolean mustChangePassword) {
        String hash = passwordEncoder.encode(INITIAL_PASSWORD);
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        tx.executeWithoutResult(status -> {
            Boolean inserted = userAccountPort.insertBootstrapAdminIfAbsent(
                    codigo, nombre, hash, role.getAuthority());
            assertThat(inserted).isTrue();
            jdbcTemplate.update(
                    "UPDATE usuarios SET activo = ?, must_change_password = ? WHERE codigo = ?",
                    activo, mustChangePassword, codigo);
        });
        return userAccountPort.findByCodigo(codigo).orElseThrow();
    }

    private static String createEgresoJson(
            String nombre,
            String rawValorLiteral,
            String concepto,
            Long numeroProvisionalMostrado) {
        if (numeroProvisionalMostrado == null) {
            return "{\"nombre\":\"%s\",\"valor\":%s,\"concepto\":\"%s\"}"
                    .formatted(nombre, rawValorLiteral, concepto);
        }
        return "{\"nombre\":\"%s\",\"valor\":%s,\"concepto\":\"%s\",\"numeroProvisionalMostrado\":%d}"
                .formatted(nombre, rawValorLiteral, concepto, numeroProvisionalMostrado);
    }

    private HttpResponse<String> sendGet(HttpClient client, String path) throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create(baseUrl() + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> sendPostJson(
            HttpClient client,
            String path,
            String jsonBody,
            String csrfToken) throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create(baseUrl() + path))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .header("X-XSRF-TOKEN", csrfToken)
                        .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> sendPostJsonWithoutCsrf(
            HttpClient client,
            String path,
            String jsonBody) throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create(baseUrl() + path))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> sendCustomMethod(
            HttpClient client,
            String method,
            String path,
            String csrfToken) throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create(baseUrl() + path))
                        .header("X-XSRF-TOKEN", csrfToken)
                        .method(method, HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private CookieManager newCookieManager() {
        return new CookieManager(null, CookiePolicy.ACCEPT_ALL);
    }

    private HttpClient newClient(CookieManager cookieManager) {
        return HttpClient.newBuilder().cookieHandler(cookieManager).build();
    }

    private String findCookieValue(CookieManager cookieManager, String cookieName) {
        return cookieManager.getCookieStore().getCookies().stream()
                .filter(c -> cookieName.equals(c.getName()))
                .map(HttpCookie::getValue)
                .findFirst()
                .orElse("");
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private record SessionHandle(HttpClient client, CookieManager cookies) {

        String csrfToken() {
            return cookies.getCookieStore().getCookies().stream()
                    .filter(c -> "XSRF-TOKEN".equals(c.getName()))
                    .map(HttpCookie::getValue)
                    .findFirst()
                    .orElse("");
        }
    }

    private record MonetaryExpectation(
            String exactValor,
            long valorVisual,
            String valorFormateado,
            String letras) {
    }

    private record CajaMenorOriginalSnapshot(
            long id,
            long numero,
            String nombre,
            BigDecimal valor,
            String concepto,
            OffsetDateTime fecha,
            String letras,
            long createdBy,
            OffsetDateTime createdAt) {
    }

    private record CajaMenorAuditRow(
            String estado,
            Long anuladoPor,
            OffsetDateTime anuladoEn,
            String motivoAnulacion) {
    }
}
