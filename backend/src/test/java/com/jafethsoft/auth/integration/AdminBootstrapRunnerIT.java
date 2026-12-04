package com.jafethsoft.auth.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.jafethsoft.auth.application.AdminBootstrapService;
import com.jafethsoft.auth.domain.AuthUserAccount;
import com.jafethsoft.auth.domain.UserAccountPort;
import com.jafethsoft.shared.infrastructure.flyway.SafeTestFlywayCleanGuard;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

/**
 * Prueba de integracion real sobre PostgreSQL 16.3 ({@code jafethsoft_test}) para
 * {@code AdminBootstrapRunner} con {@code app.auth.bootstrap.enabled=true} y verificacion
 * de la linea base fail-closed de {@code SecurityConfig} (ADR-010).
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "app.auth.bootstrap.enabled=true",
                "app.auth.bootstrap.admin-code=001",
                "app.auth.bootstrap.admin-name=ADMINISTRADOR BOOTSTRAP IT",
                "app.auth.bootstrap.admin-password=ClaveSeguraBootstrapIT#2026!"
        })
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AdminBootstrapRunnerIT {

    private static final String BOOTSTRAP_RAW_PASSWORD = "ClaveSeguraBootstrapIT#2026!";

    @LocalServerPort
    private int port;

    private final UserAccountPort userAccountPort;
    private final AdminBootstrapService adminBootstrapService;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;
    private final Flyway flyway;
    private final SafeTestFlywayCleanGuard safeTestFlywayCleanGuard;

    @Autowired
    AdminBootstrapRunnerIT(
            UserAccountPort userAccountPort,
            AdminBootstrapService adminBootstrapService,
            PasswordEncoder passwordEncoder,
            JdbcTemplate jdbcTemplate,
            Flyway flyway,
            SafeTestFlywayCleanGuard safeTestFlywayCleanGuard) {
        this.userAccountPort = userAccountPort;
        this.adminBootstrapService = adminBootstrapService;
        this.passwordEncoder = passwordEncoder;
        this.jdbcTemplate = jdbcTemplate;
        this.flyway = flyway;
        this.safeTestFlywayCleanGuard = safeTestFlywayCleanGuard;
    }

    @AfterAll
    void cleanUpTestDatabase() {
        safeTestFlywayCleanGuard.cleanAndMigrateTestDatabase(flyway);
    }

    @Test
    void shouldBootstrapInitialAdminOnStartupIdempotentlyWithArgon2Hash() {
        String currentDatabase = jdbcTemplate.queryForObject("SELECT current_database()", String.class);
        assertThat(currentDatabase).isEqualTo(SafeTestFlywayCleanGuard.ALLOWED_TEST_DATABASE);

        assertThat(userAccountPort.countUsers()).isEqualTo(1L);

        AuthUserAccount admin = userAccountPort.findByCodigo("001").orElseThrow();
        assertThat(admin.codigo()).isEqualTo("001");
        assertThat(admin.nombre()).isEqualTo("ADMINISTRADOR BOOTSTRAP IT");
        assertThat(admin.rol().authority()).isEqualTo("ROLE_ADMIN");
        assertThat(admin.activo()).isTrue();
        assertThat(admin.mustChangePassword()).isTrue();
        assertThat(admin.failedLoginAttempts()).isEqualTo((short) 0);
        assertThat(admin.passwordHash())
                .startsWith("{argon2}$argon2id$")
                .doesNotContain(BOOTSTRAP_RAW_PASSWORD);
        assertThat(passwordEncoder.matches(BOOTSTRAP_RAW_PASSWORD, admin.passwordHash())).isTrue();

        Long createdBy = jdbcTemplate.queryForObject(
                "SELECT created_by FROM usuarios WHERE id = ?",
                Long.class,
                admin.id());
        Long updatedBy = jdbcTemplate.queryForObject(
                "SELECT updated_by FROM usuarios WHERE id = ?",
                Long.class,
                admin.id());
        assertThat(createdBy).isNull();
        assertThat(updatedBy).isNull();

        // Segunda ejecucion debe ser estrictamente idempotente
        boolean createdSecondTime = adminBootstrapService.bootstrapIfEmpty();
        assertThat(createdSecondTime).isFalse();
        assertThat(userAccountPort.countUsers()).isEqualTo(1L);
        assertThat(userAccountPort.findByCodigo("001").orElseThrow().passwordHash())
                .isEqualTo(admin.passwordHash());
    }

    @Test
    void shouldEnforceFailClosedSecurityBaselineWithoutFormLoginOrBasicAuth() {
        RestClient restClient = RestClient.create("http://localhost:" + port);

        HttpProbeResult health = probe(restClient, "/actuator/health");
        assertThat(health.status()).isEqualTo(HttpStatus.OK);

        HttpProbeResult openApi = probe(restClient, "/v3/api-docs");
        assertThat(openApi.status()).isEqualTo(HttpStatus.OK);

        HttpProbeResult protectedProbe = probe(restClient, "/api/v1/protected-probe");
        assertThat(protectedProbe.status().value()).isIn(401, 403);
        assertThat(protectedProbe.wwwAuthenticateHeader()).isNull();
        assertThat(protectedProbe.locationHeader()).isNull();
    }

    private HttpProbeResult probe(RestClient restClient, String path) {
        return restClient.get()
                .uri(path)
                .exchange((request, response) -> new HttpProbeResult(
                        response.getStatusCode(),
                        response.getHeaders().getFirst("WWW-Authenticate"),
                        response.getHeaders().getFirst("Location")));
    }

    private record HttpProbeResult(
            HttpStatusCode status,
            String wwwAuthenticateHeader,
            String locationHeader) {
    }
}
