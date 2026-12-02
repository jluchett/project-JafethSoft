package com.jafethsoft.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.jafethsoft.shared.infrastructure.flyway.SafeTestFlywayCleanGuard;
import java.util.List;
import java.util.TimeZone;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Prueba de integracion del arranque del contexto Spring Boot 4.1, fuente unica
 * Flyway (database/migrations -> classpath:db/migration), semillas Ola 1,
 * Actuator health y springdoc-openapi 3.0.3 sobre jafethsoft_test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ApplicationContextAndFlywayIT {

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Flyway flyway;

    @Autowired
    private SafeTestFlywayCleanGuard safeTestFlywayCleanGuard;

    @Test
    void shouldRunAgainstIsolatedTestDatabaseAndApplyFlywayIdempotently() {
        String currentDatabase = jdbcTemplate.queryForObject("SELECT current_database()", String.class);
        assertThat(currentDatabase).isEqualTo(SafeTestFlywayCleanGuard.ALLOWED_TEST_DATABASE);
        assertThat(TimeZone.getDefault().getID()).isEqualTo("America/Bogota");

        MigrateResult firstRun = safeTestFlywayCleanGuard.cleanAndMigrateTestDatabase(flyway);
        assertThat(firstRun.migrationsExecuted).isGreaterThanOrEqualTo(2);

        MigrateResult secondRun = flyway.migrate();
        assertThat(secondRun.migrationsExecuted).isZero();

        assertThatCode(flyway::validate).doesNotThrowAnyException();

        List<String> appliedVersions = jdbcTemplate.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success = TRUE AND version IS NOT NULL ORDER BY installed_rank",
                String.class);
        assertThat(appliedVersions).contains("1", "2");

        List<String> existingTables = jdbcTemplate.queryForList(
                """
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = 'public'
                  AND table_type = 'BASE TABLE'
                """,
                String.class);
        assertThat(existingTables).contains(
                "perfiles",
                "usuarios",
                "configuracion_empresa",
                "control_consecutivos",
                "caja_menor");

        assertThat(countRows("perfiles")).isEqualTo(3);
        assertThat(countRows("control_consecutivos")).isEqualTo(4);
        assertThat(countRows("configuracion_empresa")).isEqualTo(1);
        assertThat(countRows("usuarios")).isZero();
        assertThat(countRows("caja_menor")).isZero();
    }

    @Test
    void shouldExposeActuatorHealthUpAndValidOpenApiDocs() {
        RestClient restClient = RestClient.create("http://localhost:" + port);
        JsonMapper jsonMapper = JsonMapper.builder().build();

        ResponseEntity<String> healthResponse = restClient.get()
                .uri("/actuator/health")
                .retrieve()
                .toEntity(String.class);

        assertThat(healthResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode healthJson = jsonMapper.readTree(healthResponse.getBody());
        assertThat(healthJson.get("status").asString()).isEqualTo("UP");

        ResponseEntity<String> openApiResponse = restClient.get()
                .uri("/v3/api-docs")
                .retrieve()
                .toEntity(String.class);

        assertThat(openApiResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode openApiJson = jsonMapper.readTree(openApiResponse.getBody());
        assertThat(openApiJson.get("openapi").asString()).startsWith("3.");
        assertThat(openApiJson.path("info").path("title").asString()).isEqualTo("JafethSoft Web API");
    }

    private Integer countRows(String tableName) {
        return switch (tableName) {
            case "perfiles" -> jdbcTemplate.queryForObject("SELECT COUNT(*) FROM perfiles", Integer.class);
            case "control_consecutivos" ->
                    jdbcTemplate.queryForObject("SELECT COUNT(*) FROM control_consecutivos", Integer.class);
            case "configuracion_empresa" ->
                    jdbcTemplate.queryForObject("SELECT COUNT(*) FROM configuracion_empresa", Integer.class);
            case "usuarios" -> jdbcTemplate.queryForObject("SELECT COUNT(*) FROM usuarios", Integer.class);
            case "caja_menor" -> jdbcTemplate.queryForObject("SELECT COUNT(*) FROM caja_menor", Integer.class);
            default -> throw new IllegalArgumentException("Tabla no soportada: " + tableName);
        };
    }
}
