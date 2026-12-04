package com.jafethsoft.auth.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.jafethsoft.auth.domain.AuthUserAccount;
import com.jafethsoft.auth.domain.RoleCode;
import com.jafethsoft.auth.domain.UserAccountPort;
import com.jafethsoft.auth.web.ActiveUserSessionRegistry;
import com.jafethsoft.shared.infrastructure.flyway.SafeTestFlywayCleanGuard;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pruebas de integracion exhaustivas contra Tomcat 11 + PostgreSQL 16.3 ({@code jafethsoft_test})
 * para las Lineas B, C, D y F de E3.3 ({@code TC-AUTH-02/05}, {@code TC-SEC-02/06/07}):
 * inactividad {@code 30m} y expiracion absoluta {@code 8h} via {@link MutableTestClock},
 * rotacion y revocacion multi-sesion tras {@code change-password} preservando {@code 8h},
 * expulsion inmediata ante {@code activo=false}, matriz completa RBAC (3 roles + anonimo +
 * {@code must_change_password}), headers de seguridad y rechazo CORS.
 *
 * <p>No se anota con {@code @Transactional} ni usa {@code Thread.sleep}.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import({
        MutableTestClock.TestClockConfig.class,
        AuthFlowSecurityIT.RbacProbeControllerConfig.class
})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AuthFlowSecurityIT {

    private static final String INITIAL_PASSWORD = "ClaveSeguraE33#2026!";
    private static final String UPDATED_PASSWORD = "ClaveRotadaSeguraE33#2026!";

    @LocalServerPort
    private int port;

    private final UserAccountPort userAccountPort;
    private final ActiveUserSessionRegistry activeUserSessionRegistry;
    private final PasswordEncoder passwordEncoder;
    private final MutableTestClock mutableTestClock;
    private final PlatformTransactionManager transactionManager;
    private final JdbcTemplate jdbcTemplate;
    private final Flyway flyway;
    private final SafeTestFlywayCleanGuard safeTestFlywayCleanGuard;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Autowired
    AuthFlowSecurityIT(
            UserAccountPort userAccountPort,
            ActiveUserSessionRegistry activeUserSessionRegistry,
            PasswordEncoder passwordEncoder,
            MutableTestClock mutableTestClock,
            PlatformTransactionManager transactionManager,
            JdbcTemplate jdbcTemplate,
            Flyway flyway,
            SafeTestFlywayCleanGuard safeTestFlywayCleanGuard) {
        this.userAccountPort = userAccountPort;
        this.activeUserSessionRegistry = activeUserSessionRegistry;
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
        // Avanza la ventana natural de rate limit (> 15m) entre pruebas
        mutableTestClock.advance(Duration.ofMinutes(20));
    }

    @AfterAll
    void cleanUpTestDatabase() {
        safeTestFlywayCleanGuard.cleanAndMigrateTestDatabase(flyway);
    }

    @Test
    void b1ShouldExpireSessionAfter30MinInactivityUsingMutableClock() throws Exception {
        AuthUserAccount admin = insertUser("001", "ADMIN IDLE TEST", RoleCode.ADMIN, true, false);
        SessionHandle session = loginFreshSession("001", INITIAL_PASSWORD);
        assertThat(activeUserSessionRegistry.activeSessionCount(admin.id())).isEqualTo(1);

        // T0 + 29m50s: sigue vigente y refresca ultima actividad
        mutableTestClock.advance(Duration.ofMinutes(29).plusSeconds(50));
        assertThat(sendGet(session.client(), "/api/v1/auth/me").statusCode()).isEqualTo(200);

        // T0 + 59m30s (solo 29m40s desde el ultimo acceso): sigue vigente
        mutableTestClock.advance(Duration.ofMinutes(29).plusSeconds(40));
        assertThat(sendGet(session.client(), "/api/v1/auth/me").statusCode()).isEqualTo(200);

        // +30m01s sin actividad -> 401 + Max-Age=0 + activeSessionCount == 0
        mutableTestClock.advance(Duration.ofMinutes(30).plusSeconds(1));
        HttpResponse<String> expired = sendGet(session.client(), "/api/v1/auth/me");
        assertThat(expired.statusCode()).isEqualTo(401);
        assertThat(jsonMapper.readTree(expired.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/authentication-failed");
        assertThat(expired.headers().allValues(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).startsWith("JSESSIONID=").contains("Max-Age=0"));
        assertThat(activeUserSessionRegistry.activeSessionCount(admin.id())).isZero();
    }

    @Test
    void b2ShouldExpireSessionAt8HoursAbsoluteEvenWithContinuousActivity() throws Exception {
        AuthUserAccount admin = insertUser("001", "ADMIN 8H TEST", RoleCode.ADMIN, true, false);
        SessionHandle session = loginFreshSession("001", INITIAL_PASSWORD);
        assertThat(activeUserSessionRegistry.activeSessionCount(admin.id())).isEqualTo(1);

        // Actividad continua cada 25m hasta T0 + 7h55m (19 * 25m = 475m = 7h55m)
        for (int step = 1; step <= 19; step++) {
            mutableTestClock.advance(Duration.ofMinutes(25));
            HttpResponse<String> keepAlive = sendGet(session.client(), "/api/v1/auth/me");
            assertThat(keepAlive.statusCode())
                    .as("Keepalive paso %d (%d min) debe seguir vigente", step, step * 25)
                    .isEqualTo(200);
        }

        // +6m -> T0 + 8h01m (inactividad 6m < 30m, pero tope absoluto 8h superado) -> 401
        mutableTestClock.advance(Duration.ofMinutes(6));
        HttpResponse<String> expiredAbsolute = sendGet(session.client(), "/api/v1/auth/me");
        assertThat(expiredAbsolute.statusCode()).isEqualTo(401);
        assertThat(jsonMapper.readTree(expiredAbsolute.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/authentication-failed");
        assertThat(expiredAbsolute.headers().allValues(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).startsWith("JSESSIONID=").contains("Max-Age=0"));
        assertThat(activeUserSessionRegistry.activeSessionCount(admin.id())).isZero();
    }

    @Test
    void c1ShouldRotateSessionAndCsrfRevokeOtherSessionsAndPreserve8HourDeadlineOnPasswordChange() throws Exception {
        AuthUserAccount admin = insertUser("001", "ADMIN MULTISESSION", RoleCode.ADMIN, true, false);

        // Sesion A en T0
        SessionHandle sessionA = loginFreshSession("001", INITIAL_PASSWORD);
        String jsidA1 = sessionA.sessionId();
        String csrfA1 = sessionA.csrfToken();

        // Sesion B en T0 + 10m; refrescar Sesion A en T0 + 10m para alinear su ventana de inactividad
        mutableTestClock.advance(Duration.ofMinutes(10));
        SessionHandle sessionB = loginFreshSession("001", INITIAL_PASSWORD);
        assertThat(sendGet(sessionA.client(), "/api/v1/auth/me").statusCode()).isEqualTo(200);
        assertThat(activeUserSessionRegistry.activeSessionCount(admin.id())).isEqualTo(2);

        // Mantener Sesion A y Sesion B activas hasta T0 + 4h (240m) para probar revocacion explicita (no idle)
        // Actual: T0 + 10m. 9 saltos de 25m -> T0 + 235m; luego +5m -> T0 + 240m (4h)
        for (int step = 0; step < 9; step++) {
            mutableTestClock.advance(Duration.ofMinutes(25));
            assertThat(sendGet(sessionA.client(), "/api/v1/auth/me").statusCode()).isEqualTo(200);
            assertThat(sendGet(sessionB.client(), "/api/v1/auth/me").statusCode()).isEqualTo(200);
        }
        mutableTestClock.advance(Duration.ofMinutes(5));

        // En T0 + 4h: Sesion A cambia contraseña -> 204, rotacion JSESSIONID y XSRF-TOKEN
        String changeBody = "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}"
                .formatted(INITIAL_PASSWORD, UPDATED_PASSWORD);
        HttpResponse<String> changeResp = sendPostJson(
                sessionA.client(), "/api/v1/auth/change-password", changeBody, csrfA1);
        assertThat(changeResp.statusCode()).isEqualTo(204);

        String jsidA2 = sessionA.sessionId();
        String csrfA2 = sessionA.csrfToken();
        assertThat(jsidA2).isNotBlank().isNotEqualTo(jsidA1);
        assertThat(csrfA2).isNotBlank().isNotEqualTo(csrfA1);

        // 1) JSESSIONID_A1 previa -> 401
        HttpResponse<String> replayOldSession = HttpClient.newBuilder().build().send(
                HttpRequest.newBuilder(URI.create(baseUrl() + "/api/v1/auth/me"))
                        .header(HttpHeaders.COOKIE, "JSESSIONID=" + jsidA1)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(replayOldSession.statusCode()).isEqualTo(401);

        // 2) JSESSIONID_A2 + cookie XSRF-TOKEN=csrfA2 pero cabecera vieja X-XSRF-TOKEN=csrfA1 -> 403
        HttpResponse<String> staleCsrfAttempt = sendPostEmpty(
                sessionA.client(), "/api/v1/auth/logout", csrfA1);
        assertThat(staleCsrfAttempt.statusCode()).isEqualTo(403);
        assertThat(jsonMapper.readTree(staleCsrfAttempt.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/access-denied");

        // 3) Sesion B queda revocada inmediatamente -> 401 en GET /me
        HttpResponse<String> sessionBRevoked = sendGet(sessionB.client(), "/api/v1/auth/me");
        assertThat(sessionBRevoked.statusCode()).isEqualTo(401);

        // 4) activeSessionCount == 1 (solo Sesion A2)
        assertThat(activeUserSessionRegistry.activeSessionCount(admin.id())).isEqualTo(1);

        // 5) Sesion A2 conserva JAFETH_SESSION_CREATED_AT = T0: opera hasta T0 + 7h55m y expira en T0 + 8h01m
        // Actual: T0 + 240m. 9 saltos de 25m -> T0 + 465m (7h45m); +10m -> T0 + 475m (7h55m)
        for (int step = 0; step < 9; step++) {
            mutableTestClock.advance(Duration.ofMinutes(25));
            assertThat(sendGet(sessionA.client(), "/api/v1/auth/me").statusCode()).isEqualTo(200);
        }
        mutableTestClock.advance(Duration.ofMinutes(10));
        assertThat(sendGet(sessionA.client(), "/api/v1/auth/me").statusCode()).isEqualTo(200);

        // +6m -> T0 + 8h01m (solo 4h01m tras change-password, 6m inactividad) -> 401
        mutableTestClock.advance(Duration.ofMinutes(6));
        HttpResponse<String> absoluteExpired = sendGet(sessionA.client(), "/api/v1/auth/me");
        assertThat(absoluteExpired.statusCode()).isEqualTo(401);
        assertThat(jsonMapper.readTree(absoluteExpired.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/authentication-failed");
        assertThat(activeUserSessionRegistry.activeSessionCount(admin.id())).isZero();
    }

    @Test
    void d1ShouldImmediatelyExpelInactiveUserAcrossAllSessionsAndKeepRegistryConsistent() throws Exception {
        AuthUserAccount seller = insertUser("003", "VENDEDOR ACTIVO", RoleCode.SELLER, true, false);

        SessionHandle session1 = loginFreshSession("003", INITIAL_PASSWORD);
        SessionHandle session2 = loginFreshSession("003", INITIAL_PASSWORD);
        assertThat(activeUserSessionRegistry.activeSessionCount(seller.id())).isEqualTo(2);

        assertThat(sendGet(session1.client(), "/api/v1/auth/me").statusCode()).isEqualTo(200);
        assertThat(sendGet(session2.client(), "/api/v1/_test/rbac/consulta").statusCode()).isEqualTo(200);

        // Desactivar usuario directamente en PostgreSQL
        jdbcTemplate.update("UPDATE usuarios SET activo = FALSE WHERE id = ?", seller.id());

        // Sesion 1 -> 401 inmediato + Max-Age=0 + revocacion de todas las sesiones del usuario
        HttpResponse<String> s1Resp = sendGet(session1.client(), "/api/v1/_test/rbac/consulta");
        assertThat(s1Resp.statusCode()).isEqualTo(401);
        assertThat(jsonMapper.readTree(s1Resp.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/authentication-failed");
        assertThat(s1Resp.headers().allValues(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).startsWith("JSESSIONID=").contains("Max-Age=0"));

        // Sesion 2 -> 401 inmediato
        HttpResponse<String> s2Resp = sendGet(session2.client(), "/api/v1/auth/me");
        assertThat(s2Resp.statusCode()).isEqualTo(401);
        assertThat(jsonMapper.readTree(s2Resp.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/authentication-failed");

        // Registro 100 % consistente
        assertThat(activeUserSessionRegistry.activeSessionCount(seller.id())).isZero();
    }

    @Test
    void f1ShouldEnforceCompleteRbacMatrixMustChangePasswordSecurityHeadersAndCorsRejection() throws Exception {
        insertUser("001", "ADMINISTRADOR PRINCIPAL", RoleCode.ADMIN, true, false);
        insertUser("002", "CONTADOR DEMO", RoleCode.ACCOUNTANT, true, false);
        insertUser("003", "VENDEDOR DEMO", RoleCode.SELLER, true, false);
        insertUser("004", "ADMIN NUEVO MUST CHANGE", RoleCode.ADMIN, true, true);

        // 1) Anonimo
        CookieManager anonCookies = newCookieManager();
        HttpClient anonClient = newClient(anonCookies);
        HttpResponse<String> csrfResp = sendGet(anonClient, "/api/v1/auth/csrf");
        assertThat(csrfResp.statusCode()).isEqualTo(204);
        String anonCsrf = findCookieValue(anonCookies, "XSRF-TOKEN");

        assertThat(sendGet(anonClient, "/api/v1/auth/me").statusCode()).isEqualTo(401);
        assertThat(sendPostEmpty(anonClient, "/api/v1/auth/logout", anonCsrf).statusCode()).isEqualTo(401);
        assertThat(sendPostJson(
                anonClient,
                "/api/v1/auth/change-password",
                "{\"currentPassword\":\"123456789012\",\"newPassword\":\"ABCDEFGHIJKL\"}",
                anonCsrf).statusCode()).isEqualTo(401);
        assertThat(sendGet(anonClient, "/api/v1/_test/rbac/consulta").statusCode()).isEqualTo(401);
        assertThat(sendPostEmpty(anonClient, "/api/v1/_test/rbac/crear", anonCsrf).statusCode()).isEqualTo(401);
        assertThat(sendPostEmpty(anonClient, "/api/v1/_test/rbac/anular", anonCsrf).statusCode()).isEqualTo(401);

        // 2) 02 CONTADOR (ROLE_ACCOUNTANT)
        SessionHandle accountant = loginFreshSession("002", INITIAL_PASSWORD);
        HttpResponse<String> accMe = sendGet(accountant.client(), "/api/v1/auth/me");
        assertThat(accMe.statusCode()).isEqualTo(200);
        assertThat(accMe.body()).doesNotContain("passwordHash");
        JsonNode accJson = jsonMapper.readTree(accMe.body());
        assertThat(accJson.path("rol").path("codigo").asString()).isEqualTo("02");
        assertThat(accJson.path("rol").path("nombre").asString()).isEqualTo("CONTADOR");
        assertThat(accJson.path("rol").path("authority").asString()).isEqualTo("ROLE_ACCOUNTANT");

        assertThat(sendGet(accountant.client(), "/api/v1/_test/rbac/consulta").statusCode()).isEqualTo(200);
        HttpResponse<String> accCrear = sendPostEmpty(
                accountant.client(), "/api/v1/_test/rbac/crear", accountant.csrfToken());
        assertThat(accCrear.statusCode()).isEqualTo(403);
        assertThat(jsonMapper.readTree(accCrear.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/access-denied");
        HttpResponse<String> accAnular = sendPostEmpty(
                accountant.client(), "/api/v1/_test/rbac/anular", accountant.csrfToken());
        assertThat(accAnular.statusCode()).isEqualTo(403);
        assertThat(jsonMapper.readTree(accAnular.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/access-denied");
        verifyLogoutInvalidatesSession(accountant);

        // 3) 03 VENDEDOR (ROLE_SELLER)
        SessionHandle seller = loginFreshSession("003", INITIAL_PASSWORD);
        HttpResponse<String> sellerMe = sendGet(seller.client(), "/api/v1/auth/me");
        assertThat(sellerMe.statusCode()).isEqualTo(200);
        JsonNode sellerJson = jsonMapper.readTree(sellerMe.body());
        assertThat(sellerJson.path("rol").path("codigo").asString()).isEqualTo("03");
        assertThat(sellerJson.path("rol").path("nombre").asString()).isEqualTo("VENDEDOR");
        assertThat(sellerJson.path("rol").path("authority").asString()).isEqualTo("ROLE_SELLER");

        assertThat(sendGet(seller.client(), "/api/v1/_test/rbac/consulta").statusCode()).isEqualTo(200);
        assertThat(sendPostEmpty(seller.client(), "/api/v1/_test/rbac/crear", seller.csrfToken()).statusCode())
                .isEqualTo(201);
        HttpResponse<String> sellerAnular = sendPostEmpty(
                seller.client(), "/api/v1/_test/rbac/anular", seller.csrfToken());
        assertThat(sellerAnular.statusCode()).isEqualTo(403);
        assertThat(jsonMapper.readTree(sellerAnular.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/access-denied");
        verifyLogoutInvalidatesSession(seller);

        // 4) 01 ADMINISTRADOR (ROLE_ADMIN) + headers de seguridad
        SessionHandle admin = loginFreshSession("001", INITIAL_PASSWORD);
        HttpResponse<String> adminMe = sendGet(admin.client(), "/api/v1/auth/me");
        assertThat(adminMe.statusCode()).isEqualTo(200);
        JsonNode adminJson = jsonMapper.readTree(adminMe.body());
        assertThat(adminJson.path("rol").path("codigo").asString()).isEqualTo("01");
        assertThat(adminJson.path("rol").path("nombre").asString()).isEqualTo("ADMINISTRADOR");
        assertThat(adminJson.path("rol").path("authority").asString()).isEqualTo("ROLE_ADMIN");

        assertThat(adminMe.headers().firstValue("X-Content-Type-Options")).contains("nosniff");
        assertThat(adminMe.headers().firstValue("X-Frame-Options")).contains("DENY");
        assertThat(adminMe.headers().firstValue("Referrer-Policy")).contains("no-referrer");
        assertThat(adminMe.headers().firstValue(HttpHeaders.CACHE_CONTROL).orElse("")).contains("no-store");

        assertThat(sendGet(admin.client(), "/api/v1/_test/rbac/consulta").statusCode()).isEqualTo(200);
        assertThat(sendPostEmpty(admin.client(), "/api/v1/_test/rbac/crear", admin.csrfToken()).statusCode())
                .isEqualTo(201);
        assertThat(sendPostEmpty(admin.client(), "/api/v1/_test/rbac/anular", admin.csrfToken()).statusCode())
                .isEqualTo(200);
        verifyLogoutInvalidatesSession(admin);

        // 5) Regla must_change_password = true incluso para ROLE_ADMIN (004)
        SessionHandle mustChangeAdmin = loginFreshSession("004", INITIAL_PASSWORD);
        HttpResponse<String> blockedConsulta = sendGet(mustChangeAdmin.client(), "/api/v1/_test/rbac/consulta");
        assertThat(blockedConsulta.statusCode()).isEqualTo(403);
        assertThat(jsonMapper.readTree(blockedConsulta.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/password-change-required");

        HttpResponse<String> blockedCrear = sendPostEmpty(
                mustChangeAdmin.client(), "/api/v1/_test/rbac/crear", mustChangeAdmin.csrfToken());
        assertThat(blockedCrear.statusCode()).isEqualTo(403);
        assertThat(jsonMapper.readTree(blockedCrear.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/password-change-required");

        HttpResponse<String> blockedAnular = sendPostEmpty(
                mustChangeAdmin.client(), "/api/v1/_test/rbac/anular", mustChangeAdmin.csrfToken());
        assertThat(blockedAnular.statusCode()).isEqualTo(403);
        assertThat(jsonMapper.readTree(blockedAnular.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/password-change-required");

        assertThat(sendGet(mustChangeAdmin.client(), "/api/v1/auth/me").statusCode()).isEqualTo(200);
        String changeBody = "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}"
                .formatted(INITIAL_PASSWORD, UPDATED_PASSWORD);
        assertThat(sendPostJson(
                mustChangeAdmin.client(), "/api/v1/auth/change-password", changeBody, mustChangeAdmin.csrfToken())
                .statusCode()).isEqualTo(204);

        // Tras cambiar contraseña, las 3 operaciones quedan habilitadas (200 / 201 / 200)
        assertThat(sendGet(mustChangeAdmin.client(), "/api/v1/_test/rbac/consulta").statusCode()).isEqualTo(200);
        assertThat(sendPostEmpty(
                mustChangeAdmin.client(), "/api/v1/_test/rbac/crear", mustChangeAdmin.csrfToken()).statusCode())
                .isEqualTo(201);
        assertThat(sendPostEmpty(
                mustChangeAdmin.client(), "/api/v1/_test/rbac/anular", mustChangeAdmin.csrfToken()).statusCode())
                .isEqualTo(200);
        verifyLogoutInvalidatesSession(mustChangeAdmin);

        // 6) Rechazo CORS fail-closed para Origin: https://evil.example
        HttpClient rawClient = HttpClient.newBuilder().build();
        HttpResponse<String> evilCorsGet = rawClient.send(
                HttpRequest.newBuilder(URI.create(baseUrl() + "/api/v1/auth/csrf"))
                        .header(HttpHeaders.ORIGIN, "https://evil.example")
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(evilCorsGet.headers().firstValue(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isEmpty();

        HttpResponse<String> evilCorsPreflight = rawClient.send(
                HttpRequest.newBuilder(URI.create(baseUrl() + "/api/v1/auth/login"))
                        .header(HttpHeaders.ORIGIN, "https://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(evilCorsPreflight.headers().firstValue(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isEmpty();
    }

    @Test
    void g1ShouldRecoverCsrfAndLoginCleanlyWithObsoleteSessionsAndEnforceCsrf() throws Exception {
        AuthUserAccount user001 = insertUser("001", "ADMIN OBSOLETE TEST", RoleCode.ADMIN, true, false);
        AuthUserAccount user002 = insertUser("002", "VENDEDOR ACTIVO", RoleCode.SELLER, true, false);
        AuthUserAccount user003 = insertUser("003", "CONTADOR INACTIVO 1", RoleCode.ACCOUNTANT, true, false);
        AuthUserAccount user004 = insertUser("004", "CONTADOR INACTIVO 2", RoleCode.ACCOUNTANT, true, false);
        insertUser("005", "ADMIN MUST CHANGE", RoleCode.ADMIN, true, true);

        // 1) Sesion expirada por limite absoluto de 8h (viva en Tomcat): health=200, csrf=204 + limpia cookie, sin SecurityContext vivo
        SessionHandle absExpired = loginFreshSession("001", INITIAL_PASSWORD);
        String oldAbsJsid = absExpired.sessionId();
        for (int i = 0; i < 19; i++) {
            mutableTestClock.advance(Duration.ofMinutes(25));
            assertThat(sendGet(absExpired.client(), "/api/v1/auth/me").statusCode()).isEqualTo(200);
        }
        mutableTestClock.advance(Duration.ofMinutes(6)); // T0 + 8h01m

        HttpResponse<String> healthWithExpired = sendGet(absExpired.client(), "/actuator/health");
        assertThat(healthWithExpired.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(healthWithExpired.body()).get("status").asString()).isEqualTo("UP");

        HttpResponse<String> csrfAfterAbs = sendGet(absExpired.client(), "/api/v1/auth/csrf");
        assertThat(csrfAfterAbs.statusCode()).isEqualTo(204);
        assertThat(csrfAfterAbs.headers().allValues(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).startsWith("JSESSIONID=").contains("Max-Age=0"));
        assertThat(absExpired.csrfToken()).isNotBlank();
        assertThat(activeUserSessionRegistry.activeSessionCount(user001.id())).isZero();

        // Reenviar JSESSIONID previo a /me debe fallar con 401 (sin SecurityContext vivo)
        HttpResponse<String> replayAbs = HttpClient.newBuilder().build().send(
                HttpRequest.newBuilder(URI.create(baseUrl() + "/api/v1/auth/me"))
                        .header(HttpHeaders.COOKIE, "JSESSIONID=" + oldAbsJsid)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(replayAbs.statusCode()).isEqualTo(401);

        // Re-login limpio con el nuevo XSRF-TOKEN emitido tras recuperacion
        String login001Body = "{\"codigo\":\"001\",\"password\":\"%s\"}".formatted(INITIAL_PASSWORD);
        HttpResponse<String> reloginAfterCsrf = sendPostJson(
                absExpired.client(), "/api/v1/auth/login", login001Body, absExpired.csrfToken());
        assertThat(reloginAfterCsrf.statusCode()).isEqualTo(200);
        assertThat(absExpired.sessionId()).isNotBlank().isNotEqualTo(oldAbsJsid);
        assertThat(sendGet(absExpired.client(), "/api/v1/auth/me").statusCode()).isEqualTo(200);

        // 2) Sesion expirada por inactividad 30m: POST /login SIN CSRF sigue bloqueado (403); CON CSRF recupera 200
        String oldIdleJsid = absExpired.sessionId();
        mutableTestClock.advance(Duration.ofMinutes(30).plusSeconds(1));

        HttpResponse<String> loginWithoutCsrf = absExpired.client().send(
                HttpRequest.newBuilder(URI.create(baseUrl() + "/api/v1/auth/login"))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .POST(HttpRequest.BodyPublishers.ofString(login001Body))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(loginWithoutCsrf.statusCode()).isEqualTo(403);
        assertThat(jsonMapper.readTree(loginWithoutCsrf.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/access-denied");

        HttpResponse<String> loginDirectlyAfterIdle = sendPostJson(
                absExpired.client(), "/api/v1/auth/login", login001Body, absExpired.csrfToken());
        assertThat(loginDirectlyAfterIdle.statusCode()).isEqualTo(200);
        assertThat(absExpired.sessionId()).isNotBlank().isNotEqualTo(oldIdleJsid);
        assertThat(sendGet(absExpired.client(), "/api/v1/auth/me").statusCode()).isEqualTo(200);
        verifyLogoutInvalidatesSession(absExpired);

        // 3) Usuario desactivado (activo=false): health=200, csrf=204 revocando todas sus sesiones
        SessionHandle inactiveS1 = loginFreshSession("001", INITIAL_PASSWORD);
        SessionHandle inactiveS2 = loginFreshSession("001", INITIAL_PASSWORD);
        assertThat(activeUserSessionRegistry.activeSessionCount(user001.id())).isEqualTo(2);
        jdbcTemplate.update("UPDATE usuarios SET activo = FALSE WHERE codigo = ?", "001");

        assertThat(sendGet(inactiveS1.client(), "/actuator/health").statusCode()).isEqualTo(200);
        HttpResponse<String> csrfOnInactive = sendGet(inactiveS1.client(), "/api/v1/auth/csrf");
        assertThat(csrfOnInactive.statusCode()).isEqualTo(204);
        assertThat(csrfOnInactive.headers().allValues(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).startsWith("JSESSIONID=").contains("Max-Age=0"));
        assertThat(activeUserSessionRegistry.activeSessionCount(user001.id())).isZero();
        assertThat(sendGet(inactiveS2.client(), "/api/v1/auth/me").statusCode()).isEqualTo(401);

        // 4) POST /login con sesion de usuario inactivo intentando entrar como el mismo inactivo -> 401 sin sesion viva
        SessionHandle inactiveSelf = loginFreshSession("003", INITIAL_PASSWORD);
        jdbcTemplate.update("UPDATE usuarios SET activo = FALSE WHERE codigo = ?", "003");
        String login003Body = "{\"codigo\":\"003\",\"password\":\"%s\"}".formatted(INITIAL_PASSWORD);
        HttpResponse<String> reloginInactiveSelf = sendPostJson(
                inactiveSelf.client(), "/api/v1/auth/login", login003Body, inactiveSelf.csrfToken());
        assertThat(reloginInactiveSelf.statusCode()).isEqualTo(401);
        assertThat(reloginInactiveSelf.headers().allValues(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).startsWith("JSESSIONID=").contains("Max-Age=0"));
        assertThat(activeUserSessionRegistry.activeSessionCount(user003.id())).isZero();
        assertThat(sendGet(inactiveSelf.client(), "/api/v1/auth/me").statusCode()).isEqualTo(401);

        // 5) POST /login con sesion de usuario inactivo cambiando a otro usuario activo (002) -> 200 OK
        SessionHandle inactiveSwitch = loginFreshSession("004", INITIAL_PASSWORD);
        jdbcTemplate.update("UPDATE usuarios SET activo = FALSE WHERE codigo = ?", "004");
        String login002Body = "{\"codigo\":\"002\",\"password\":\"%s\"}".formatted(INITIAL_PASSWORD);
        HttpResponse<String> switchToActive = sendPostJson(
                inactiveSwitch.client(), "/api/v1/auth/login", login002Body, inactiveSwitch.csrfToken());
        assertThat(switchToActive.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(switchToActive.body()).get("codigo").asString()).isEqualTo("002");
        assertThat(activeUserSessionRegistry.activeSessionCount(user004.id())).isZero();
        assertThat(activeUserSessionRegistry.activeSessionCount(user002.id())).isEqualTo(1);
        HttpResponse<String> meAfterSwitch = sendGet(inactiveSwitch.client(), "/api/v1/auth/me");
        assertThat(meAfterSwitch.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(meAfterSwitch.body()).get("codigo").asString()).isEqualTo("002");
        verifyLogoutInvalidatesSession(inactiveSwitch);

        // 6) Usuario con must_change_password=true bloqueado en recursos operativos pero habilitado para POST /login
        SessionHandle mustChangeSession = loginFreshSession("005", INITIAL_PASSWORD);
        HttpResponse<String> blockedProbe = sendGet(mustChangeSession.client(), "/api/v1/_test/rbac/consulta");
        assertThat(blockedProbe.statusCode()).isEqualTo(403);
        assertThat(jsonMapper.readTree(blockedProbe.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/password-change-required");

        HttpResponse<String> reloginFromMustChange = sendPostJson(
                mustChangeSession.client(), "/api/v1/auth/login", login002Body, mustChangeSession.csrfToken());
        assertThat(reloginFromMustChange.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(reloginFromMustChange.body()).get("codigo").asString()).isEqualTo("002");
        assertThat(sendGet(mustChangeSession.client(), "/api/v1/_test/rbac/consulta").statusCode()).isEqualTo(200);
        verifyLogoutInvalidatesSession(mustChangeSession);
    }

    @Test
    void g2ShouldHideCsrfTokenParameterInOpenApiSpec() throws Exception {
        HttpClient rawClient = HttpClient.newBuilder().build();
        HttpResponse<String> openApiResp = sendGet(rawClient, "/v3/api-docs");
        assertThat(openApiResp.statusCode()).isEqualTo(200);

        JsonNode csrfGetOp = jsonMapper.readTree(openApiResp.body())
                .path("paths")
                .path("/api/v1/auth/csrf")
                .path("get");
        assertThat(csrfGetOp.isMissingNode()).isFalse();
        JsonNode parameters = csrfGetOp.path("parameters");
        assertThat(parameters.isMissingNode() || parameters.isEmpty())
                .as("GET /api/v1/auth/csrf no debe exponer CsrfToken como parametro en OpenAPI (AUD-E3-03)")
                .isTrue();
    }

    private void verifyLogoutInvalidatesSession(SessionHandle handle) throws Exception {
        String jsidBeforeLogout = handle.sessionId();
        HttpResponse<String> logoutResp = sendPostEmpty(
                handle.client(), "/api/v1/auth/logout", handle.csrfToken());
        assertThat(logoutResp.statusCode()).isEqualTo(204);
        assertThat(logoutResp.headers().allValues(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).startsWith("JSESSIONID=").contains("Max-Age=0"));

        HttpResponse<String> replay = HttpClient.newBuilder().build().send(
                HttpRequest.newBuilder(URI.create(baseUrl() + "/api/v1/auth/me"))
                        .header(HttpHeaders.COOKIE, "JSESSIONID=" + jsidBeforeLogout)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(replay.statusCode()).isEqualTo(401);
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

    private HttpResponse<String> sendPostEmpty(
            HttpClient client,
            String path,
            String csrfToken) throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create(baseUrl() + path))
                        .header("X-XSRF-TOKEN", csrfToken)
                        .POST(HttpRequest.BodyPublishers.noBody())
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
        List<HttpCookie> cookies = cookieManager.getCookieStore().getCookies();
        return cookies.stream()
                .filter(c -> cookieName.equals(c.getName()))
                .map(HttpCookie::getValue)
                .findFirst()
                .orElse("");
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private record SessionHandle(HttpClient client, CookieManager cookies) {

        String sessionId() {
            return cookies.getCookieStore().getCookies().stream()
                    .filter(c -> "JSESSIONID".equals(c.getName()))
                    .map(HttpCookie::getValue)
                    .findFirst()
                    .orElse("");
        }

        String csrfToken() {
            return cookies.getCookieStore().getCookies().stream()
                    .filter(c -> "XSRF-TOKEN".equals(c.getName()))
                    .map(HttpCookie::getValue)
                    .findFirst()
                    .orElse("");
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class RbacProbeControllerConfig {

        @Bean
        RbacProbeController rbacProbeController() {
            return new RbacProbeController();
        }
    }

    @RestController
    @RequestMapping("/api/v1/_test/rbac")
    static class RbacProbeController {

        @GetMapping("/consulta")
        @PreAuthorize("hasAnyRole('ADMIN','ACCOUNTANT','SELLER')")
        public ResponseEntity<String> consulta() {
            return ResponseEntity.ok("consulta-ok");
        }

        @PostMapping("/crear")
        @PreAuthorize("hasAnyRole('ADMIN','SELLER')")
        public ResponseEntity<String> crear() {
            return ResponseEntity.status(HttpStatus.CREATED).body("crear-ok");
        }

        @PostMapping("/anular")
        @PreAuthorize("hasRole('ADMIN')")
        public ResponseEntity<String> anular() {
            return ResponseEntity.ok("anular-ok");
        }
    }
}
