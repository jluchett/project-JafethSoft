package com.jafethsoft.treasury.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.jafethsoft.auth.application.LoginRateLimitService;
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
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.LongStream;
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
 * Pruebas de concurrencia HTTP real contra Tomcat 11 ({@code RANDOM_PORT}) y PostgreSQL 16.3
 * ({@code jafethsoft_test}) para el modulo {@code treasury} (E4.3):
 * consulta provisional sin bloqueo y deteccion de cambio entre dos usuarios ({@code TC-CON-01},
 * {@code TC-CON-04}), asignacion atomica de 20 consecutivos contiguos sin duplicados bajo 20 hilos
 * HTTP simultaneos ({@code TC-CON-02}) y serializacion de 8 anulaciones concurrentes sobre el mismo
 * egreso con exactamente 1 {@code 200 OK} y 7 {@code 409 Conflict} ({@code TC-IMM-04}).
 *
 * <p>No usa mocks, {@code @Transactional} de prueba ni {@code Thread.sleep}.</p>
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.hikari.maximum-pool-size=25",
                "spring.datasource.hikari.minimum-idle=2"
        })
@ActiveProfiles("test")
@Import(MutableTestClock.TestClockConfig.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class EgresoConcurrencyIT {

    private static final String USER_PASSWORD = "ClaveConcurrenciaE43#2026!";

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
    EgresoConcurrencyIT(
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
    void shouldServeProvisionalWithoutLockingAndDetectChangeBetweenTwoUsers() throws Exception {
        insertUser("001", "ADMIN PROVISIONAL", RoleCode.ADMIN);
        insertUser("003", "VENDEDOR PROVISIONAL", RoleCode.SELLER);

        SessionCredentials sellerSession = loginAndExtractCredentials("003");
        SessionCredentials adminSession = loginAndExtractCredentials("001");

        // 1) TC-CON-01: 3 llamadas consecutivas retornan 1 sin bloquear ni incrementar BD
        HttpClient client = HttpClient.newBuilder().build();
        for (int attempt = 1; attempt <= 3; attempt++) {
            HttpResponse<String> resp = sendGetWithSession(
                    client, "/api/v1/egresos/siguiente-numero-provisional", sellerSession);
            assertThat(resp.statusCode()).isEqualTo(200);
            JsonNode json = jsonMapper.readTree(resp.body());
            assertThat(json.get("tipoDocumento").asString()).isEqualTo("CAJA_MENOR");
            assertThat(json.get("numeroProvisional").asLong()).isEqualTo(1L);
            assertThat(json.get("esProvisional").asBoolean()).isTrue();
        }
        assertThat(queryUltimoNumeroCajaMenor()).isZero();

        // 2) TC-CON-04: SELLER y ADMIN ven provisional 1; SELLER guarda (#1, false); ADMIN guarda (#2, true)
        JsonNode adminProvisional = jsonMapper.readTree(
                sendGetWithSession(client, "/api/v1/egresos/siguiente-numero-provisional", adminSession).body());
        assertThat(adminProvisional.get("numeroProvisional").asLong()).isEqualTo(1L);

        HttpResponse<String> sellerCreated = sendPostWithSession(
                client,
                "/api/v1/egresos",
                "{\"nombre\":\"BENEFICIARIO VENDEDOR\",\"valor\":15000.00,\"concepto\":\"Compra 1\",\"numeroProvisionalMostrado\":1}",
                sellerSession);
        assertThat(sellerCreated.statusCode()).isEqualTo(201);
        JsonNode sellerJson = jsonMapper.readTree(sellerCreated.body());
        assertThat(sellerJson.get("numero").asLong()).isEqualTo(1L);
        assertThat(sellerJson.get("numeroCambioRespectoProvisional").asBoolean()).isFalse();

        HttpResponse<String> adminCreated = sendPostWithSession(
                client,
                "/api/v1/egresos",
                "{\"nombre\":\"BENEFICIARIO ADMIN\",\"valor\":22000.00,\"concepto\":\"Compra 2\",\"numeroProvisionalMostrado\":1}",
                adminSession);
        assertThat(adminCreated.statusCode()).isEqualTo(201);
        JsonNode adminJson = jsonMapper.readTree(adminCreated.body());
        assertThat(adminJson.get("numero").asLong()).isEqualTo(2L);
        assertThat(adminJson.get("numeroCambioRespectoProvisional").asBoolean()).isTrue();
        assertThat(queryUltimoNumeroCajaMenor()).isEqualTo(2L);
    }

    @Test
    void shouldAssign20UniqueContiguousConsecutivesUnder20ConcurrentHttpRequests() throws Exception {
        insertUser("001", "ADMIN CONCURRENTE", RoleCode.ADMIN);
        insertUser("002", "VENDEDOR CONCURRENTE 1", RoleCode.SELLER);
        insertUser("003", "VENDEDOR CONCURRENTE 2", RoleCode.SELLER);
        insertUser("004", "VENDEDOR CONCURRENTE 3", RoleCode.SELLER);

        List<SessionCredentials> sessions = List.of(
                loginAndExtractCredentials("001"),
                loginAndExtractCredentials("002"),
                loginAndExtractCredentials("003"),
                loginAndExtractCredentials("004"));

        int totalThreads = 20;
        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch readyLatch = new CountDownLatch(totalThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<HttpResponse<String>>> futures = new ArrayList<>(totalThreads);

        try {
            for (int i = 0; i < totalThreads; i++) {
                int index = i;
                SessionCredentials session = sessions.get(index % sessions.size());
                Callable<HttpResponse<String>> task = () -> {
                    HttpClient threadClient = HttpClient.newBuilder().build();
                    String payload = """
                            {"nombre":"BENEFICIARIO CONCURRENTE #%d","valor":%d.00,"concepto":"Egreso paralelo #%d","numeroProvisionalMostrado":1}
                            """.formatted(index + 1, 1000 + (index * 100), index + 1);
                    readyLatch.countDown();
                    if (!startLatch.await(15, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Timeout esperando barrera de inicio concurrente.");
                    }
                    return sendPostWithSession(threadClient, "/api/v1/egresos", payload, session);
                };
                futures.add(executor.submit(task));
            }

            assertThat(readyLatch.await(15, TimeUnit.SECONDS))
                    .as("Los %d hilos deben estar listos antes del disparo simultaneo", totalThreads)
                    .isTrue();
            startLatch.countDown();

            Set<Long> assignedNumbers = new HashSet<>();
            for (Future<HttpResponse<String>> future : futures) {
                HttpResponse<String> response = future.get(30, TimeUnit.SECONDS);
                assertThat(response.statusCode())
                        .as("Respuesta HTTP concurrente debe ser 201 (body=%s)", response.body())
                        .isEqualTo(201);
                JsonNode node = jsonMapper.readTree(response.body());
                long numero = node.get("numero").asLong();
                assertThat(response.headers().firstValue(HttpHeaders.LOCATION))
                        .contains("/api/v1/egresos/" + numero);
                assignedNumbers.add(numero);
            }

            List<Long> sorted = assignedNumbers.stream().sorted().toList();
            List<Long> expected = LongStream.rangeClosed(1L, totalThreads).boxed().toList();
            assertThat(sorted).containsExactlyElementsOf(expected);
        } finally {
            shutdownExecutor(executor);
        }

        assertThat(queryUltimoNumeroCajaMenor()).isEqualTo(20L);
        Long rowCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM caja_menor", Long.class);
        assertThat(rowCount).isEqualTo(20L);
    }

    @Test
    void shouldAllowSingleSuccessAndRejectConcurrentAnnulmentsWith409() throws Exception {
        insertUser("001", "ADMIN ANULACION 1", RoleCode.ADMIN);
        insertUser("010", "ADMIN ANULACION 2", RoleCode.ADMIN);

        SessionCredentials admin1 = loginAndExtractCredentials("001");
        SessionCredentials admin2 = loginAndExtractCredentials("010");
        List<SessionCredentials> adminSessions = List.of(admin1, admin2);

        HttpClient setupClient = HttpClient.newBuilder().build();
        HttpResponse<String> created = sendPostWithSession(
                setupClient,
                "/api/v1/egresos",
                "{\"nombre\":\"PROVEEDOR ANULACION CONCURRENTE\",\"valor\":55000.00,\"concepto\":\"Compra original inmutable\"}",
                admin1);
        assertThat(created.statusCode()).isEqualTo(201);
        long numero = jsonMapper.readTree(created.body()).get("numero").asLong();

        OriginalRowSnapshot beforeSnapshot = fetchOriginalRowSnapshot(numero);

        int totalThreads = 8;
        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch readyLatch = new CountDownLatch(totalThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<AnnulmentAttemptResult>> futures = new ArrayList<>(totalThreads);

        try {
            for (int i = 0; i < totalThreads; i++) {
                int index = i;
                SessionCredentials session = adminSessions.get(index % adminSessions.size());
                String motivo = "Anulacion concurrente hilo #" + (index + 1);
                Callable<AnnulmentAttemptResult> task = () -> {
                    HttpClient threadClient = HttpClient.newBuilder().build();
                    String payload = "{\"motivo\":\"%s\"}".formatted(motivo);
                    readyLatch.countDown();
                    if (!startLatch.await(15, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Timeout esperando barrera de anulacion concurrente.");
                    }
                    HttpResponse<String> response = sendPostWithSession(
                            threadClient, "/api/v1/egresos/" + numero + "/anular", payload, session);
                    return new AnnulmentAttemptResult(motivo, response);
                };
                futures.add(executor.submit(task));
            }

            assertThat(readyLatch.await(15, TimeUnit.SECONDS)).isTrue();
            startLatch.countDown();

            int okCount = 0;
            int conflictCount = 0;
            String winnerMotivo = null;

            for (Future<AnnulmentAttemptResult> future : futures) {
                AnnulmentAttemptResult attempt = future.get(30, TimeUnit.SECONDS);
                int status = attempt.response().statusCode();
                if (status == 200) {
                    okCount++;
                    winnerMotivo = attempt.motivo();
                    JsonNode body = jsonMapper.readTree(attempt.response().body());
                    assertThat(body.get("estado").asString()).isEqualTo("ANULADO");
                    assertThat(body.path("anulacion").path("motivo").asString()).isEqualTo(attempt.motivo());
                } else {
                    assertThat(status)
                            .as("Los hilos perdedores deben recibir 409 Conflict (body=%s)", attempt.response().body())
                            .isEqualTo(409);
                    assertThat(attempt.response().headers().firstValue(HttpHeaders.CONTENT_TYPE).orElse(""))
                            .contains("application/problem+json");
                    assertThat(jsonMapper.readTree(attempt.response().body()).get("type").asString())
                            .isEqualTo("https://jafethsoft.local/problems/business-conflict");
                    conflictCount++;
                }
            }

            assertThat(okCount).isEqualTo(1);
            assertThat(conflictCount).isEqualTo(totalThreads - 1);
            assertThat(winnerMotivo).isNotNull();

            // Verificar en PostgreSQL que los 9 campos originales permanecen intactos y el motivo es el del ganador
            assertThat(fetchOriginalRowSnapshot(numero)).isEqualTo(beforeSnapshot);
            String estadoInDb = jdbcTemplate.queryForObject(
                    "SELECT estado FROM caja_menor WHERE numero = ?", String.class, numero);
            String motivoInDb = jdbcTemplate.queryForObject(
                    "SELECT motivo_anulacion FROM caja_menor WHERE numero = ?", String.class, numero);
            Long anuladoPorInDb = jdbcTemplate.queryForObject(
                    "SELECT anulado_por FROM caja_menor WHERE numero = ?", Long.class, numero);
            OffsetDateTime anuladoEnInDb = jdbcTemplate.queryForObject(
                    "SELECT anulado_en FROM caja_menor WHERE numero = ?",
                    (rs, rowNum) -> rs.getObject("anulado_en", OffsetDateTime.class),
                    numero);

            assertThat(estadoInDb).isEqualTo("ANULADO");
            assertThat(motivoInDb).isEqualTo(winnerMotivo);
            assertThat(anuladoPorInDb).isNotNull();
            assertThat(anuladoEnInDb).isNotNull();
            assertThat(anuladoEnInDb.toInstant()).isAfterOrEqualTo(beforeSnapshot.createdAt().toInstant());
        } finally {
            shutdownExecutor(executor);
        }
    }

    private long queryUltimoNumeroCajaMenor() {
        Long value = jdbcTemplate.queryForObject(
                "SELECT ultimo_numero FROM control_consecutivos WHERE tipo_documento = 'CAJA_MENOR'",
                Long.class);
        assertThat(value).isNotNull();
        return value;
    }

    private OriginalRowSnapshot fetchOriginalRowSnapshot(long numero) {
        return jdbcTemplate.queryForObject(
                """
                SELECT id, numero, nombre, valor, concepto, fecha, letras, created_by, created_at
                FROM caja_menor
                WHERE numero = ?
                """,
                (rs, rowNum) -> new OriginalRowSnapshot(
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

    private void insertUser(String codigo, String nombre, RoleCode role) {
        String hash = passwordEncoder.encode(USER_PASSWORD);
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        tx.executeWithoutResult(status -> {
            Boolean inserted = userAccountPort.insertBootstrapAdminIfAbsent(
                    codigo, nombre, hash, role.getAuthority());
            assertThat(inserted).isTrue();
            jdbcTemplate.update(
                    "UPDATE usuarios SET activo = TRUE, must_change_password = FALSE WHERE codigo = ?",
                    codigo);
        });
    }

    private SessionCredentials loginAndExtractCredentials(String codigo) throws Exception {
        CookieManager cookieManager = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        HttpClient client = HttpClient.newBuilder().cookieHandler(cookieManager).build();

        HttpResponse<String> csrfResp = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl() + "/api/v1/auth/csrf")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(csrfResp.statusCode()).isEqualTo(204);
        String initialCsrf = findCookieValue(cookieManager, "XSRF-TOKEN");

        String loginBody = "{\"codigo\":\"%s\",\"password\":\"%s\"}".formatted(codigo, USER_PASSWORD);
        HttpResponse<String> loginResp = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl() + "/api/v1/auth/login"))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .header("X-XSRF-TOKEN", initialCsrf)
                        .POST(HttpRequest.BodyPublishers.ofString(loginBody))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(loginResp.statusCode()).isEqualTo(200);

        String sessionId = findCookieValue(cookieManager, "JSESSIONID");
        String rotatedCsrf = findCookieValue(cookieManager, "XSRF-TOKEN");
        assertThat(sessionId).isNotBlank();
        assertThat(rotatedCsrf).isNotBlank();
        return new SessionCredentials(sessionId, rotatedCsrf);
    }

    private HttpResponse<String> sendGetWithSession(
            HttpClient client,
            String path,
            SessionCredentials session) throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create(baseUrl() + path))
                        .header(HttpHeaders.COOKIE, session.cookieHeader())
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> sendPostWithSession(
            HttpClient client,
            String path,
            String jsonBody,
            SessionCredentials session) throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create(baseUrl() + path))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .header(HttpHeaders.COOKIE, session.cookieHeader())
                        .header("X-XSRF-TOKEN", session.csrfToken())
                        .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static String findCookieValue(CookieManager cookieManager, String cookieName) {
        return cookieManager.getCookieStore().getCookies().stream()
                .filter(c -> cookieName.equals(c.getName()))
                .map(HttpCookie::getValue)
                .findFirst()
                .orElse("");
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private static void shutdownExecutor(ExecutorService executor) {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(15, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException ex) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private record SessionCredentials(String sessionId, String csrfToken) {

        String cookieHeader() {
            return "JSESSIONID=" + sessionId + "; XSRF-TOKEN=" + csrfToken;
        }
    }

    private record AnnulmentAttemptResult(String motivo, HttpResponse<String> response) {
    }

    private record OriginalRowSnapshot(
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
}
