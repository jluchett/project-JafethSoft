package com.jafethsoft.auth.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.jafethsoft.auth.application.AdminBootstrapService;
import com.jafethsoft.auth.domain.AuthUserAccount;
import com.jafethsoft.auth.domain.RoleCode;
import com.jafethsoft.auth.domain.UserAccountPort;
import com.jafethsoft.shared.infrastructure.flyway.SafeTestFlywayCleanGuard;
import com.jafethsoft.shared.web.CorrelationIdFilter;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pruebas de integracion exhaustivas contra Tomcat 11 + PostgreSQL 16.3 ({@code jafethsoft_test})
 * para las Lineas A y E de E3.3 ({@code TC-AUTH-01/03/04}):
 * concurrencia real en fuerza bruta ({@code >= 12} hilos) y {@code AdminBootstrapService} ({@code 8} hilos),
 * anti-enumeracion 4 vias, desbloqueo determinista a {@code +15m01s} con {@link MutableTestClock},
 * rate limiting por IP ({@code 20 req / 15m}) y resistencia anti-spoofing de cabeceras proxy.
 *
 * <p>No se anota con {@code @Transactional} ni usa {@code Thread.sleep}.</p>
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.hikari.maximum-pool-size=25",
                "app.auth.bootstrap.enabled=false",
                "app.auth.bootstrap.admin-code=001",
                "app.auth.bootstrap.admin-name=ADMINISTRADOR CONCURRENTE IT",
                "app.auth.bootstrap.admin-password=ClaveBootstrapConcurrente#2026!"
        })
@ActiveProfiles("test")
@Import(MutableTestClock.TestClockConfig.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BruteForceAndRateLimitIT {

    private static final String VALID_PASSWORD = "ClaveCorrectaSegura#2026!";
    private static final String WRONG_PASSWORD = "ClaveIncorrectaSegura#2026!";
    private static final String BOOTSTRAP_PASSWORD = "ClaveBootstrapConcurrente#2026!";

    @LocalServerPort
    private int port;

    private final UserAccountPort userAccountPort;
    private final AdminBootstrapService adminBootstrapService;
    private final PasswordEncoder passwordEncoder;
    private final MutableTestClock mutableTestClock;
    private final PlatformTransactionManager transactionManager;
    private final JdbcTemplate jdbcTemplate;
    private final Flyway flyway;
    private final SafeTestFlywayCleanGuard safeTestFlywayCleanGuard;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Autowired
    BruteForceAndRateLimitIT(
            UserAccountPort userAccountPort,
            AdminBootstrapService adminBootstrapService,
            PasswordEncoder passwordEncoder,
            MutableTestClock mutableTestClock,
            PlatformTransactionManager transactionManager,
            JdbcTemplate jdbcTemplate,
            Flyway flyway,
            SafeTestFlywayCleanGuard safeTestFlywayCleanGuard) {
        this.userAccountPort = userAccountPort;
        this.adminBootstrapService = adminBootstrapService;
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
        // Avanza la ventana natural de rate limit (> 15m) entre pruebas sin mutar codigo productivo
        mutableTestClock.advance(Duration.ofMinutes(20));
    }

    @AfterAll
    void cleanUpTestDatabase() {
        safeTestFlywayCleanGuard.cleanAndMigrateTestDatabase(flyway);
    }

    @Test
    void a1ShouldLockAccountAtomicallyUnder12ConcurrentFailedLoginsWithoutLostUpdatesOr500() throws Exception {
        insertUser("001", "ADMIN CONCURRENCIA", RoleCode.ADMIN, true, false);
        Instant t0 = mutableTestClock.instant();
        String csrfToken = fetchCsrfToken(newClient(newCookieManager()));

        int concurrentThreads = 12;
        ExecutorService executor = Executors.newFixedThreadPool(concurrentThreads);
        CountDownLatch readyLatch = new CountDownLatch(concurrentThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<HttpResponse<String>>> futures = new ArrayList<>(concurrentThreads);

        try {
            for (int i = 0; i < concurrentThreads; i++) {
                int index = i;
                Callable<HttpResponse<String>> task = () -> {
                    HttpClient threadClient = HttpClient.newBuilder().build();
                    readyLatch.countDown();
                    if (!startLatch.await(15, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Timeout esperando barrera de inicio concurrente.");
                    }
                    return sendLoginWithExplicitCsrf(
                            threadClient,
                            "001",
                            WRONG_PASSWORD,
                            csrfToken,
                            "a1-concurrent-" + index);
                };
                futures.add(executor.submit(task));
            }

            assertThat(readyLatch.await(15, TimeUnit.SECONDS)).isTrue();
            startLatch.countDown();

            for (Future<HttpResponse<String>> future : futures) {
                HttpResponse<String> response = future.get(30, TimeUnit.SECONDS);
                assertThat(response.statusCode()).isEqualTo(401);
                assertThat(response.headers().firstValue(HttpHeaders.CONTENT_TYPE).orElse(""))
                        .contains("application/problem+json");
                assertThat(jsonMapper.readTree(response.body()).get("type").asString())
                        .isEqualTo("https://jafethsoft.local/problems/authentication-failed");
            }
        } finally {
            shutdownExecutor(executor);
        }

        AuthUserAccount snapshot = userAccountPort.findByCodigo("001").orElseThrow();
        assertThat(snapshot.failedLoginAttempts()).isEqualTo((short) 5);
        assertThat(snapshot.lockedUntil()).isEqualTo(t0.plus(Duration.ofMinutes(15)));

        // Intento inmediato con contraseña CORRECTA devuelve 401 y no emite JSESSIONID
        CookieManager verifyCookies = newCookieManager();
        HttpClient verifyClient = newClient(verifyCookies);
        String verifyCsrf = fetchCsrfToken(verifyClient);
        HttpResponse<String> lockedAttempt = sendLogin(verifyClient, "001", VALID_PASSWORD, verifyCsrf);
        assertThat(lockedAttempt.statusCode()).isEqualTo(401);
        assertThat(findCookieValue(verifyCookies, "JSESSIONID")).isEmpty();
    }

    @Test
    void a2ShouldSerialize8ConcurrentAdminBootstrapCallsViaAdvisoryLockWithZeroDuplicateErrors() throws Exception {
        assertThat(userAccountPort.countUsers()).isZero();

        int concurrentThreads = 8;
        ExecutorService executor = Executors.newFixedThreadPool(concurrentThreads);
        CountDownLatch readyLatch = new CountDownLatch(concurrentThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>(concurrentThreads);

        try {
            for (int i = 0; i < concurrentThreads; i++) {
                futures.add(executor.submit(() -> {
                    readyLatch.countDown();
                    if (!startLatch.await(15, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Timeout esperando barrera de bootstrap concurrente.");
                    }
                    return adminBootstrapService.bootstrapIfEmpty();
                }));
            }

            assertThat(readyLatch.await(15, TimeUnit.SECONDS)).isTrue();
            startLatch.countDown();

            int createdCount = 0;
            int skippedCount = 0;
            for (Future<Boolean> future : futures) {
                Boolean created = future.get(30, TimeUnit.SECONDS);
                if (Boolean.TRUE.equals(created)) {
                    createdCount++;
                } else {
                    skippedCount++;
                }
            }

            assertThat(createdCount).isEqualTo(1);
            assertThat(skippedCount).isEqualTo(concurrentThreads - 1);
        } finally {
            shutdownExecutor(executor);
        }

        assertThat(userAccountPort.countUsers()).isEqualTo(1L);
        AuthUserAccount admin = userAccountPort.findByCodigo("001").orElseThrow();
        assertThat(admin.rol().authority()).isEqualTo("ROLE_ADMIN");
        assertThat(admin.activo()).isTrue();
        assertThat(admin.mustChangePassword()).isTrue();
        assertThat(passwordEncoder.matches(BOOTSTRAP_PASSWORD, admin.passwordHash())).isTrue();
    }

    @Test
    void a3ShouldEnforceFourWayAntiEnumerationAndDeterministic15MinLockoutRecovery() throws Exception {
        insertUser("001", "ADMIN ACTIVO", RoleCode.ADMIN, true, false);
        insertUser("002", "CONTADOR INACTIVO", RoleCode.ACCOUNTANT, false, false);
        insertUser("003", "VENDEDOR BLOQUEABLE", RoleCode.SELLER, true, false);

        CookieManager cookies = newCookieManager();
        HttpClient client = newClient(cookies);
        String csrf = fetchCsrfToken(client);
        Instant t0 = mutableTestClock.instant();

        // 4 fallos sobre 003 no bloquean todavia
        for (int attempt = 1; attempt <= 4; attempt++) {
            HttpResponse<String> resp = sendLogin(client, "003", WRONG_PASSWORD, csrf);
            assertThat(resp.statusCode()).isEqualTo(401);
            AuthUserAccount state = userAccountPort.findByCodigo("003").orElseThrow();
            assertThat(state.failedLoginAttempts()).isEqualTo((short) attempt);
            assertThat(state.lockedUntil()).isNull();
        }

        // 5o fallo bloquea 003 por 15m
        HttpResponse<String> fifthResp = sendLogin(client, "003", WRONG_PASSWORD, csrf);
        assertThat(fifthResp.statusCode()).isEqualTo(401);
        AuthUserAccount lockedState = userAccountPort.findByCodigo("003").orElseThrow();
        assertThat(lockedState.failedLoginAttempts()).isEqualTo((short) 5);
        assertThat(lockedState.lockedUntil()).isEqualTo(t0.plus(Duration.ofMinutes(15)));

        // Comparacion anti-enumeracion 4 vias (TC-AUTH-03): 100 % indistinguibles
        HttpResponse<String> unknownUserResp = sendLogin(client, "999", VALID_PASSWORD, csrf);
        HttpResponse<String> badPasswordResp = sendLogin(client, "001", WRONG_PASSWORD, csrf);
        HttpResponse<String> inactiveUserResp = sendLogin(client, "002", VALID_PASSWORD, csrf);
        HttpResponse<String> lockedUserResp = sendLogin(client, "003", VALID_PASSWORD, csrf);

        List<HttpResponse<String>> fourWay = List.of(
                unknownUserResp, badPasswordResp, inactiveUserResp, lockedUserResp);
        JsonNode baseline = jsonMapper.readTree(unknownUserResp.body());
        Set<String> expectedFields = extractFieldNames(baseline);

        for (HttpResponse<String> response : fourWay) {
            assertThat(response.statusCode()).isEqualTo(401);
            assertThat(response.headers().firstValue(HttpHeaders.CONTENT_TYPE).orElse(""))
                    .contains("application/problem+json");
            JsonNode node = jsonMapper.readTree(response.body());
            assertThat(node.get("type").asString()).isEqualTo(baseline.get("type").asString());
            assertThat(node.get("title").asString()).isEqualTo(baseline.get("title").asString());
            assertThat(node.get("detail").asString()).isEqualTo(baseline.get("detail").asString());
            assertThat(node.get("status").asInt()).isEqualTo(401);
            assertThat(node.get("instance").asString()).isEqualTo("/api/v1/auth/login");
            assertThat(extractFieldNames(node)).isEqualTo(expectedFields);
        }

        // A +14m59s la clave correcta sobre 003 sigue bloqueada (401)
        mutableTestClock.advance(Duration.ofMinutes(14).plusSeconds(59));
        HttpResponse<String> stillLocked = sendLogin(client, "003", VALID_PASSWORD, csrf);
        assertThat(stillLocked.statusCode()).isEqualTo(401);

        // A +15m01s la clave correcta sobre 003 retorna 200 y limpia contador/bloqueo
        mutableTestClock.advance(Duration.ofSeconds(2));
        CookieManager unlockedCookies = newCookieManager();
        HttpClient unlockedClient = newClient(unlockedCookies);
        String unlockedCsrf = fetchCsrfToken(unlockedClient);
        HttpResponse<String> unlockedOk = sendLogin(unlockedClient, "003", VALID_PASSWORD, unlockedCsrf);
        assertThat(unlockedOk.statusCode()).isEqualTo(200);

        AuthUserAccount afterUnlock = userAccountPort.findByCodigo("003").orElseThrow();
        assertThat(afterUnlock.failedLoginAttempts()).isZero();
        assertThat(afterUnlock.lockedUntil()).isNull();
        assertThat(afterUnlock.lastLoginAt()).isEqualTo(mutableTestClock.instant());

        // 3 fallos + 1 acierto sobre 001 (ya tenia 1 fallo previo -> 2 adicionales = 3) reinician contador a 0
        assertThat(sendLogin(client, "001", WRONG_PASSWORD, csrf).statusCode()).isEqualTo(401);
        assertThat(sendLogin(client, "001", WRONG_PASSWORD, csrf).statusCode()).isEqualTo(401);
        assertThat(userAccountPort.findByCodigo("001").orElseThrow().failedLoginAttempts()).isEqualTo((short) 3);

        CookieManager resetCookies = newCookieManager();
        HttpClient resetClient = newClient(resetCookies);
        String resetCsrf = fetchCsrfToken(resetClient);
        assertThat(sendLogin(resetClient, "001", VALID_PASSWORD, resetCsrf).statusCode()).isEqualTo(200);
        assertThat(userAccountPort.findByCodigo("001").orElseThrow().failedLoginAttempts()).isZero();

        // Avanzar ventana de rate limit y verificar que 1 fallo tras expirar un bloqueo reinicia en 1 (sin DoS)
        mutableTestClock.advance(Duration.ofMinutes(20));
        for (int i = 0; i < 5; i++) {
            assertThat(sendLogin(client, "003", WRONG_PASSWORD, csrf).statusCode()).isEqualTo(401);
        }
        assertThat(userAccountPort.findByCodigo("003").orElseThrow().lockedUntil()).isNotNull();

        mutableTestClock.advance(Duration.ofMinutes(15).plusSeconds(1));
        assertThat(sendLogin(client, "003", WRONG_PASSWORD, csrf).statusCode()).isEqualTo(401);

        AuthUserAccount postExpirySingleFail = userAccountPort.findByCodigo("003").orElseThrow();
        assertThat(postExpirySingleFail.failedLoginAttempts()).isEqualTo((short) 1);
        assertThat(postExpirySingleFail.lockedUntil()).isNull();
    }

    @Test
    void e1ShouldEnforce20ReqPer15MinRateLimitIgnoringSpoofedForwardedHeadersAndRecover() throws Exception {
        insertUser("001", "ADMIN RATE LIMIT", RoleCode.ADMIN, true, false);
        CookieManager cookies = newCookieManager();
        HttpClient client = newClient(cookies);
        String csrf = fetchCsrfToken(client);

        for (int i = 1; i <= 20; i++) {
            HttpResponse<String> response = sendLoginWithSpoofedProxyHeaders(client, "001", WRONG_PASSWORD, csrf, i);
            assertThat(response.statusCode())
                    .as("Intento %d debe pasar rate limit y devolver 401", i)
                    .isEqualTo(401);
        }

        // Intento #21 con una 21a IP falsificada en X-Forwarded-For / X-Real-IP / Forwarded -> 429
        HttpResponse<String> rateLimited = sendLoginWithSpoofedProxyHeaders(client, "001", WRONG_PASSWORD, csrf, 21);
        assertThat(rateLimited.statusCode()).isEqualTo(429);
        assertThat(rateLimited.headers().firstValue(HttpHeaders.CONTENT_TYPE).orElse(""))
                .contains("application/problem+json");
        String retryAfterHeader = rateLimited.headers().firstValue(HttpHeaders.RETRY_AFTER).orElse("");
        assertThat(retryAfterHeader).isNotBlank();
        assertThat(Long.parseLong(retryAfterHeader)).isPositive();
        assertThat(rateLimited.headers().firstValue(CorrelationIdFilter.CORRELATION_ID_HEADER)).isPresent();
        assertThat(jsonMapper.readTree(rateLimited.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/rate-limit-exceeded");

        // Avanzar reloj +15m01s libera la ventana deslizante sin Thread.sleep
        mutableTestClock.advance(Duration.ofMinutes(15).plusSeconds(1));
        HttpResponse<String> recovered = sendLoginWithSpoofedProxyHeaders(client, "001", WRONG_PASSWORD, csrf, 22);
        assertThat(recovered.statusCode()).isEqualTo(401);
    }

    private void insertUser(
            String codigo,
            String nombre,
            RoleCode role,
            boolean activo,
            boolean mustChangePassword) {
        String hash = passwordEncoder.encode(VALID_PASSWORD);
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
    }

    private CookieManager newCookieManager() {
        return new CookieManager(null, CookiePolicy.ACCEPT_ALL);
    }

    private HttpClient newClient(CookieManager cookieManager) {
        return HttpClient.newBuilder().cookieHandler(cookieManager).build();
    }

    private String fetchCsrfToken(HttpClient client) throws Exception {
        HttpResponse<String> resp = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl() + "/api/v1/auth/csrf")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(resp.statusCode()).isEqualTo(204);
        return resp.headers().allValues(HttpHeaders.SET_COOKIE).stream()
                .filter(header -> header.startsWith("XSRF-TOKEN="))
                .map(header -> {
                    int semi = header.indexOf(';');
                    return header.substring("XSRF-TOKEN=".length(), semi >= 0 ? semi : header.length());
                })
                .filter(v -> !v.isBlank())
                .findFirst()
                .orElseThrow();
    }

    private HttpResponse<String> sendLogin(
            HttpClient client,
            String codigo,
            String password,
            String csrfToken) throws Exception {
        String body = "{\"codigo\":\"%s\",\"password\":\"%s\"}".formatted(codigo, password);
        return client.send(
                HttpRequest.newBuilder(URI.create(baseUrl() + "/api/v1/auth/login"))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .header("X-XSRF-TOKEN", csrfToken)
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> sendLoginWithExplicitCsrf(
            HttpClient client,
            String codigo,
            String password,
            String csrfToken,
            String correlationId) throws Exception {
        String body = "{\"codigo\":\"%s\",\"password\":\"%s\"}".formatted(codigo, password);
        return client.send(
                HttpRequest.newBuilder(URI.create(baseUrl() + "/api/v1/auth/login"))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .header(HttpHeaders.COOKIE, "XSRF-TOKEN=" + csrfToken)
                        .header("X-XSRF-TOKEN", csrfToken)
                        .header(CorrelationIdFilter.CORRELATION_ID_HEADER, correlationId)
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> sendLoginWithSpoofedProxyHeaders(
            HttpClient client,
            String codigo,
            String password,
            String csrfToken,
            int spoofIndex) throws Exception {
        String body = "{\"codigo\":\"%s\",\"password\":\"%s\"}".formatted(codigo, password);
        return client.send(
                HttpRequest.newBuilder(URI.create(baseUrl() + "/api/v1/auth/login"))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .header("X-XSRF-TOKEN", csrfToken)
                        .header("X-Forwarded-For", "203.0.113." + spoofIndex)
                        .header("X-Real-IP", "198.51.100." + spoofIndex)
                        .header("Forwarded", "for=192.0.2." + spoofIndex)
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private Set<String> extractFieldNames(JsonNode node) {
        return new HashSet<>(node.propertyNames());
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

    private void shutdownExecutor(ExecutorService executor) {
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
}
