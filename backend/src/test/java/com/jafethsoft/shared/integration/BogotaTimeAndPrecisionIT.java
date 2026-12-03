package com.jafethsoft.shared.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.jafethsoft.shared.application.ConsecutiveService;
import com.jafethsoft.shared.application.MoneyFormatter;
import com.jafethsoft.shared.application.NumberToWordsService;
import com.jafethsoft.shared.domain.ConsecutivoAsignado;
import com.jafethsoft.shared.domain.TipoDocumento;
import com.jafethsoft.shared.infrastructure.flyway.SafeTestFlywayCleanGuard;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Pruebas de integracion reales sobre PostgreSQL 16.3 (jafethsoft_test) para zona horaria
 * America/Bogota y precision monetaria NUMERIC(14,2) (TC-MON-03, TC-MON-01, ADR-008, CMP-11).
 */
@SpringBootTest
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BogotaTimeAndPrecisionIT {

    private static final ZoneId BOGOTA_ZONE = ZoneId.of("America/Bogota");
    private static final ZoneOffset BOGOTA_OFFSET = ZoneOffset.ofHours(-5);

    private final ConsecutiveService consecutiveService;
    private final MoneyFormatter moneyFormatter;
    private final NumberToWordsService numberToWordsService;
    private final Clock clock;
    private final ZoneId businessZoneId;
    private final PlatformTransactionManager transactionManager;
    private final JdbcTemplate jdbcTemplate;
    private final Flyway flyway;
    private final SafeTestFlywayCleanGuard safeTestFlywayCleanGuard;

    private Long syntheticUserId;

    @Autowired
    BogotaTimeAndPrecisionIT(
            ConsecutiveService consecutiveService,
            MoneyFormatter moneyFormatter,
            NumberToWordsService numberToWordsService,
            Clock clock,
            ZoneId businessZoneId,
            PlatformTransactionManager transactionManager,
            JdbcTemplate jdbcTemplate,
            Flyway flyway,
            SafeTestFlywayCleanGuard safeTestFlywayCleanGuard) {
        this.consecutiveService = consecutiveService;
        this.moneyFormatter = moneyFormatter;
        this.numberToWordsService = numberToWordsService;
        this.clock = clock;
        this.businessZoneId = businessZoneId;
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

        Long adminPerfilId = jdbcTemplate.queryForObject(
                "SELECT id FROM perfiles WHERE codigo = ?",
                Long.class,
                "01");
        assertThat(adminPerfilId).isNotNull();

        // Hash sintetico de >= 60 caracteres para respetar ck_usuarios_password_hash_min_len sin secretos reales
        String syntheticPasswordHash = "{noop}" + "x".repeat(60);
        syntheticUserId = jdbcTemplate.queryForObject(
                """
                INSERT INTO usuarios (codigo, nombre, password_hash, perfil_id)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """,
                Long.class,
                "USR_TEST_SHARED",
                "Usuario Sintetico Integracion Shared",
                syntheticPasswordHash,
                adminPerfilId);
        assertThat(syntheticUserId).isNotNull();
    }

    @AfterAll
    void cleanUpTestDatabase() {
        safeTestFlywayCleanGuard.cleanAndMigrateTestDatabase(flyway);
    }

    @Test
    void tcMon03ShouldPreserveBogotaBusinessDayAtMidnightBoundaryAgainstUtcShift() {
        String postgresTimezone = jdbcTemplate.queryForObject("SHOW TIMEZONE", String.class);
        assertThat(postgresTimezone).isEqualTo("America/Bogota");
        assertThat(clock.getZone()).isEqualTo(BOGOTA_ZONE);
        assertThat(businessZoneId).isEqualTo(BOGOTA_ZONE);

        // 2026-11-27 23:30:00-05:00 corresponde a 2026-11-28 04:30:00Z en UTC
        OffsetDateTime fechaBordeMedianoche = OffsetDateTime.of(2026, 11, 27, 23, 30, 0, 0, BOGOTA_OFFSET);
        assertThat(fechaBordeMedianoche.withOffsetSameInstant(ZoneOffset.UTC))
                .isEqualTo(OffsetDateTime.of(2026, 11, 28, 4, 30, 0, 0, ZoneOffset.UTC));

        BigDecimal valor = moneyFormatter.normalizarAlmacenamiento(new BigDecimal("45000.00"));
        String letras = numberToWordsService.convertir(valor);

        Long numeroInsertado = newRequiresNewTransactionTemplate().execute(status -> {
            ConsecutivoAsignado consecutivo =
                    consecutiveService.obtenerSiguienteDefinitivo(TipoDocumento.CAJA_MENOR);
            jdbcTemplate.update(
                    """
                    INSERT INTO caja_menor (numero, nombre, valor, concepto, fecha, letras, estado, created_by)
                    VALUES (?, ?, ?, ?, ?, ?, 'ACTIVO', ?)
                    """,
                    consecutivo.numero(),
                    "BENEFICIARIO BORDE MEDIANOCHE",
                    valor,
                    "EGRESO PRUEBA BORDE MEDIANOCHE BOGOTA",
                    fechaBordeMedianoche,
                    letras,
                    syntheticUserId);
            return consecutivo.numero();
        });
        assertThat(numeroInsertado).isEqualTo(1L);

        OffsetDateTime inicioDia27 = LocalDate.of(2026, 11, 27).atStartOfDay(BOGOTA_ZONE).toOffsetDateTime();
        OffsetDateTime finDia27 = LocalDate.of(2026, 11, 28).atStartOfDay(BOGOTA_ZONE).toOffsetDateTime();

        List<CajaMenorFechaRow> registrosDia27 = jdbcTemplate.query(
                """
                SELECT numero, fecha
                FROM caja_menor
                WHERE fecha >= ? AND fecha < ?
                ORDER BY numero
                """,
                (rs, rowNum) -> new CajaMenorFechaRow(
                        rs.getLong("numero"),
                        rs.getObject("fecha", OffsetDateTime.class)),
                inicioDia27,
                finDia27);

        assertThat(registrosDia27).hasSize(1);
        assertThat(registrosDia27.getFirst().numero()).isEqualTo(1L);
        assertThat(registrosDia27.getFirst().fecha().atZoneSameInstant(BOGOTA_ZONE).toOffsetDateTime())
                .isEqualTo(fechaBordeMedianoche);

        OffsetDateTime inicioDia28 = LocalDate.of(2026, 11, 28).atStartOfDay(BOGOTA_ZONE).toOffsetDateTime();
        OffsetDateTime finDia28 = LocalDate.of(2026, 11, 29).atStartOfDay(BOGOTA_ZONE).toOffsetDateTime();

        List<CajaMenorFechaRow> registrosDia28 = jdbcTemplate.query(
                """
                SELECT numero, fecha
                FROM caja_menor
                WHERE fecha >= ? AND fecha < ?
                ORDER BY numero
                """,
                (rs, rowNum) -> new CajaMenorFechaRow(
                        rs.getLong("numero"),
                        rs.getObject("fecha", OffsetDateTime.class)),
                inicioDia28,
                finDia28);

        assertThat(registrosDia28).isEmpty();
    }

    @Test
    void tcMon01ShouldPersistExactNumericScaleTwoWhileFormattingHalfUpAndWords() {
        List<ExpectedMonetaryCase> cases = List.of(
                new ExpectedMonetaryCase(
                        new BigDecimal("1500.49"),
                        "$ 1.500",
                        "MIL QUINIENTOS PESOS M/L"),
                new ExpectedMonetaryCase(
                        new BigDecimal("1500.50"),
                        "$ 1.501",
                        "MIL QUINIENTOS UN PESOS M/L"),
                new ExpectedMonetaryCase(
                        new BigDecimal("1002.50"),
                        "$ 1.003",
                        "MIL TRES PESOS M/L"),
                new ExpectedMonetaryCase(
                        new BigDecimal("1501.50"),
                        "$ 1.502",
                        "MIL QUINIENTOS DOS PESOS M/L"));

        OffsetDateTime fechaOperacion = OffsetDateTime.of(2026, 11, 27, 14, 15, 0, 0, BOGOTA_OFFSET);

        for (int i = 0; i < cases.size(); i++) {
            ExpectedMonetaryCase testCase = cases.get(i);
            int index = i + 1;
            newRequiresNewTransactionTemplate().executeWithoutResult(status -> {
                ConsecutivoAsignado consecutivo =
                        consecutiveService.obtenerSiguienteDefinitivo(TipoDocumento.CAJA_MENOR);
                BigDecimal valorAlmacenado = moneyFormatter.normalizarAlmacenamiento(testCase.rawAmount());
                String letras = numberToWordsService.convertir(testCase.rawAmount());

                jdbcTemplate.update(
                        """
                        INSERT INTO caja_menor (numero, nombre, valor, concepto, fecha, letras, estado, created_by)
                        VALUES (?, ?, ?, ?, ?, ?, 'ACTIVO', ?)
                        """,
                        consecutivo.numero(),
                        "BENEFICIARIO PRECISION " + index,
                        valorAlmacenado,
                        "EGRESO PRUEBA NUMERIC(14,2) #" + index,
                        fechaOperacion,
                        letras,
                        syntheticUserId);
            });
        }

        List<CajaMenorMonetaryRow> storedRows = jdbcTemplate.query(
                """
                SELECT numero, valor, letras
                FROM caja_menor
                ORDER BY numero
                """,
                (rs, rowNum) -> new CajaMenorMonetaryRow(
                        rs.getLong("numero"),
                        rs.getBigDecimal("valor"),
                        rs.getString("letras")));

        assertThat(storedRows).hasSize(cases.size());

        for (int i = 0; i < cases.size(); i++) {
            ExpectedMonetaryCase expected = cases.get(i);
            CajaMenorMonetaryRow actual = storedRows.get(i);

            assertThat(actual.numero()).isEqualTo(i + 1L);
            assertThat(actual.valor().scale()).isEqualTo(2);
            assertThat(actual.valor().toPlainString()).isEqualTo(expected.rawAmount().toPlainString());

            String formattedCop = moneyFormatter.formatearCopSinDecimales(actual.valor());
            assertThat(formattedCop).isEqualTo(expected.expectedCopFormatted());
            // Verifica que el formateo visual HALF_UP no altera el BigDecimal leido de PostgreSQL
            assertThat(actual.valor().scale()).isEqualTo(2);
            assertThat(actual.valor().toPlainString()).isEqualTo(expected.rawAmount().toPlainString());

            assertThat(actual.letras()).isEqualTo(expected.expectedWords());
        }
    }

    private TransactionTemplate newRequiresNewTransactionTemplate() {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return template;
    }

    private record CajaMenorFechaRow(long numero, OffsetDateTime fecha) {}

    private record CajaMenorMonetaryRow(long numero, BigDecimal valor, String letras) {}

    private record ExpectedMonetaryCase(
            BigDecimal rawAmount,
            String expectedCopFormatted,
            String expectedWords) {}
}
