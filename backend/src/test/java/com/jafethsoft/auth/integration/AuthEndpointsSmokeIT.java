package com.jafethsoft.auth.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.jafethsoft.auth.application.LoginRateLimitService;
import com.jafethsoft.auth.domain.RoleCode;
import com.jafethsoft.auth.domain.UserAccountPort;
import com.jafethsoft.shared.infrastructure.flyway.SafeTestFlywayCleanGuard;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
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
 * Prueba de integracion smoke real contra PostgreSQL 16.3 ({@code jafethsoft_test})
 * para el ciclo completo de endpoints de {@code E3.2}:
 * {@code GET /csrf} -> {@code POST /login} -> {@code GET /me} ->
 * {@code POST /change-password} (con rotacion de {@code JSESSIONID} y {@code XSRF-TOKEN}) ->
 * {@code POST /logout} -> {@code 401} en {@code /me}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AuthEndpointsSmokeIT {

    private static final String INITIAL_PASSWORD = "ClaveInicialSmoke#2026!";
    private static final String UPDATED_PASSWORD = "ClaveActualizadaSmoke#2026!";

    @LocalServerPort
    private int port;

    private final UserAccountPort userAccountPort;
    private final PasswordEncoder passwordEncoder;
    private final LoginRateLimitService loginRateLimitService;
    private final PlatformTransactionManager transactionManager;
    private final JdbcTemplate jdbcTemplate;
    private final Flyway flyway;
    private final SafeTestFlywayCleanGuard safeTestFlywayCleanGuard;

    @Autowired
    AuthEndpointsSmokeIT(
            UserAccountPort userAccountPort,
            PasswordEncoder passwordEncoder,
            LoginRateLimitService loginRateLimitService,
            PlatformTransactionManager transactionManager,
            JdbcTemplate jdbcTemplate,
            Flyway flyway,
            SafeTestFlywayCleanGuard safeTestFlywayCleanGuard) {
        this.userAccountPort = userAccountPort;
        this.passwordEncoder = passwordEncoder;
        this.loginRateLimitService = loginRateLimitService;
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
        loginRateLimitService.clear();

        String initialHash = passwordEncoder.encode(INITIAL_PASSWORD);
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        Boolean inserted = tx.execute(status -> userAccountPort.insertBootstrapAdminIfAbsent(
                "001",
                "ADMINISTRADOR SMOKE IT",
                initialHash,
                RoleCode.ADMIN.getAuthority()));
        assertThat(inserted).isTrue();
    }

    @AfterAll
    void cleanUpTestDatabase() {
        safeTestFlywayCleanGuard.cleanAndMigrateTestDatabase(flyway);
    }

    @Test
    void shouldCompleteFullAuthLifecycleWithSessionAndCsrfRotationAgainstPostgres() throws Exception {
        CookieManager cookieManager = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        HttpClient client = HttpClient.newBuilder().cookieHandler(cookieManager).build();
        JsonMapper jsonMapper = JsonMapper.builder().build();
        String baseUrl = "http://localhost:" + port;

        // 1) GET /api/v1/auth/csrf -> 204 + XSRF-TOKEN
        HttpResponse<String> csrfResponse = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/csrf")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(csrfResponse.statusCode()).isEqualTo(204);
        String csrf1 = findCookieValue(cookieManager, "XSRF-TOKEN");
        assertThat(csrf1).isNotBlank();

        // 2) POST /api/v1/auth/login -> 200 + JSESSIONID + XSRF-TOKEN rotado
        String loginBody = """
                {
                  "codigo": "001",
                  "password": "%s"
                }
                """.formatted(INITIAL_PASSWORD);
        HttpResponse<String> loginResponse = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/login"))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .header("X-XSRF-TOKEN", csrf1)
                        .POST(HttpRequest.BodyPublishers.ofString(loginBody))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(loginResponse.statusCode()).isEqualTo(200);
        JsonNode loginJson = jsonMapper.readTree(loginResponse.body());
        assertThat(loginJson.get("codigo").asString()).isEqualTo("001");
        assertThat(loginJson.path("rol").path("authority").asString()).isEqualTo("ROLE_ADMIN");
        assertThat(loginJson.get("mustChangePassword").asBoolean()).isTrue();
        assertThat(loginResponse.body()).doesNotContain("passwordHash");

        String jsid1 = findCookieValue(cookieManager, "JSESSIONID");
        String csrf2 = findCookieValue(cookieManager, "XSRF-TOKEN");
        assertThat(jsid1).isNotBlank();
        assertThat(csrf2).isNotBlank().isNotEqualTo(csrf1);

        // 3) GET /api/v1/auth/me -> 200 con identidad vigente
        HttpResponse<String> meBeforeChange = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/me")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(meBeforeChange.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(meBeforeChange.body()).get("mustChangePassword").asBoolean()).isTrue();

        // 4) POST /api/v1/auth/change-password -> 204 + rotacion JSESSIONID y XSRF-TOKEN
        String changeBody = """
                {
                  "currentPassword": "%s",
                  "newPassword": "%s"
                }
                """.formatted(INITIAL_PASSWORD, UPDATED_PASSWORD);
        HttpResponse<String> changeResponse = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/change-password"))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .header("X-XSRF-TOKEN", csrf2)
                        .POST(HttpRequest.BodyPublishers.ofString(changeBody))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(changeResponse.statusCode()).isEqualTo(204);

        String jsid2 = findCookieValue(cookieManager, "JSESSIONID");
        String csrf3 = findCookieValue(cookieManager, "XSRF-TOKEN");
        assertThat(jsid2).isNotBlank().isNotEqualTo(jsid1);
        assertThat(csrf3).isNotBlank().isNotEqualTo(csrf2);

        // Verificar /me refleja mustChangePassword=false
        HttpResponse<String> meAfterChange = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/me")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(meAfterChange.statusCode()).isEqualTo(200);
        assertThat(jsonMapper.readTree(meAfterChange.body()).get("mustChangePassword").asBoolean()).isFalse();

        // 5) POST /api/v1/auth/logout -> 204 + expiracion de cookies
        HttpResponse<String> logoutResponse = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/logout"))
                        .header("X-XSRF-TOKEN", csrf3)
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(logoutResponse.statusCode()).isEqualTo(204);
        List<String> logoutSetCookies = logoutResponse.headers().allValues(HttpHeaders.SET_COOKIE);
        assertThat(logoutSetCookies)
                .anySatisfy(c -> assertThat(c).startsWith("JSESSIONID=").contains("Max-Age=0"));

        // 6) GET /api/v1/auth/me tras logout -> 401 RFC 9457 (incluso reenviando JSESSIONID previo)
        HttpResponse<String> meAfterLogout = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/me"))
                        .header(HttpHeaders.COOKIE, "JSESSIONID=" + jsid2)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(meAfterLogout.statusCode()).isEqualTo(401);
        assertThat(meAfterLogout.headers().firstValue(HttpHeaders.CONTENT_TYPE).orElse(""))
                .contains("application/problem+json");
        assertThat(jsonMapper.readTree(meAfterLogout.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/authentication-failed");
    }

    @Test
    void secE305ShouldBlockPercentEncodedBypassAttemptsOnRealTomcat() throws Exception {
        CookieManager cookieManager = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        HttpClient client = HttpClient.newBuilder().cookieHandler(cookieManager).build();
        JsonMapper jsonMapper = JsonMapper.builder().build();
        String baseUrl = "http://localhost:" + port;

        // 1) Iniciar sesion con usuario must_change_password = true
        HttpResponse<String> csrfResponse = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/csrf")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(csrfResponse.statusCode()).isEqualTo(204);
        String csrfToken = findCookieValue(cookieManager, "XSRF-TOKEN");

        String loginBody = """
                {
                  "codigo": "001",
                  "password": "%s"
                }
                """.formatted(INITIAL_PASSWORD);
        HttpResponse<String> loginResponse = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/login"))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .header("X-XSRF-TOKEN", csrfToken)
                        .POST(HttpRequest.BodyPublishers.ofString(loginBody))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(loginResponse.statusCode()).isEqualTo(200);
        String rotatedCsrf = findCookieValue(cookieManager, "XSRF-TOKEN");
        String activeJsid = findCookieValue(cookieManager, "JSESSIONID");

        // 2) GET /%61pi/v1/protected-probe con must_change_password = true -> 403 password-change-required
        HttpResponse<String> encodedMustChange = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/%61pi/v1/protected-probe")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(encodedMustChange.statusCode()).isEqualTo(403);
        assertThat(jsonMapper.readTree(encodedMustChange.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/password-change-required");

        // 3) Desactivar usuario en PostgreSQL y reintentar GET /%61pi/v1/protected-probe -> 401 e invalidacion
        jdbcTemplate.update("UPDATE usuarios SET activo = FALSE WHERE codigo = ?", "001");
        HttpResponse<String> encodedInactive = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/%61pi/v1/protected-probe")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(encodedInactive.statusCode()).isEqualTo(401);
        assertThat(jsonMapper.readTree(encodedInactive.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/authentication-failed");
        assertThat(encodedInactive.headers().allValues(HttpHeaders.SET_COOKIE))
                .anySatisfy(c -> assertThat(c).startsWith("JSESSIONID=").contains("Max-Age=0"));

        // Reenviar el JSESSIONID invalidado a /me sigue respondiendo 401
        HttpResponse<String> replayInvalidated = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/me"))
                        .header(HttpHeaders.COOKIE, "JSESSIONID=" + activeJsid)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(replayInvalidated.statusCode()).isEqualTo(401);

        // 4) Agotar rate limit (19 intentos adicionales tras el login inicial = 20) y verificar 429 en /api/v1/auth/%6cogin
        String badLogin = "{\"codigo\":\"001\",\"password\":\"Incorrecta2026!\"}";
        for (int i = 0; i < 19; i++) {
            HttpResponse<String> attempt = client.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/login"))
                            .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                            .header("X-XSRF-TOKEN", rotatedCsrf)
                            .POST(HttpRequest.BodyPublishers.ofString(badLogin))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(attempt.statusCode()).isEqualTo(401);
        }

        HttpResponse<String> encodedRateLimited = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/auth/%6cogin"))
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .header("X-XSRF-TOKEN", rotatedCsrf)
                        .POST(HttpRequest.BodyPublishers.ofString(badLogin))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(encodedRateLimited.statusCode()).isEqualTo(429);
        assertThat(encodedRateLimited.headers().firstValue(HttpHeaders.RETRY_AFTER)).isPresent();
        assertThat(jsonMapper.readTree(encodedRateLimited.body()).get("type").asString())
                .isEqualTo("https://jafethsoft.local/problems/rate-limit-exceeded");
    }

    private String findCookieValue(CookieManager cookieManager, String cookieName) {
        return cookieManager.getCookieStore().getCookies().stream()
                .filter(cookie -> cookieName.equals(cookie.getName()))
                .map(HttpCookie::getValue)
                .findFirst()
                .orElse("");
    }
}
