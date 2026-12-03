package com.jafethsoft.shared.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jafethsoft.shared.application.ConsecutiveService;
import com.jafethsoft.shared.domain.ConsecutivoAsignado;
import com.jafethsoft.shared.domain.ConsecutivoProvisional;
import com.jafethsoft.shared.domain.TipoDocumento;
import com.jafethsoft.shared.infrastructure.flyway.SafeTestFlywayCleanGuard;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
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
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.LongStream;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Pruebas de integracion reales sobre PostgreSQL 16.3 (jafethsoft_test) para ConsecutiveService
 * (TC-CON-01, TC-CON-02, TC-CON-03, ADR-007, CMP-04):
 * consulta provisional sin bloqueo, concurrencia real con >= 20 hilos bajo SELECT ... FOR UPDATE,
 * rollback inducido sin huecos fantasma, control Propagation.MANDATORY y bloqueo pesimista real.
 *
 * <p>No se anota con @Transactional para garantizar transacciones reales e independientes en BD.</p>
 */
@SpringBootTest(properties = "spring.datasource.hikari.maximum-pool-size=25")
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ConsecutiveServiceIT {

    private static final int CONCURRENT_THREADS = 20;

    private final ConsecutiveService consecutiveService;
    private final PlatformTransactionManager transactionManager;
    private final JdbcTemplate jdbcTemplate;
    private final Flyway flyway;
    private final SafeTestFlywayCleanGuard safeTestFlywayCleanGuard;

    @Autowired
    ConsecutiveServiceIT(
            ConsecutiveService consecutiveService,
            PlatformTransactionManager transactionManager,
            JdbcTemplate jdbcTemplate,
            Flyway flyway,
            SafeTestFlywayCleanGuard safeTestFlywayCleanGuard) {
        this.consecutiveService = consecutiveService;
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
    }

    @AfterAll
    void cleanUpTestDatabase() {
        safeTestFlywayCleanGuard.cleanAndMigrateTestDatabase(flyway);
    }

    @Test
    void tcCon01ShouldQueryProvisionalConsecutiveWithoutLockingOrReserving() {
        updateUltimoNumero(TipoDocumento.CAJA_MENOR, 100L);

        for (int attempt = 1; attempt <= 3; attempt++) {
            ConsecutivoProvisional provisional =
                    consecutiveService.consultarSiguienteProvisional(TipoDocumento.CAJA_MENOR);

            assertThat(provisional.tipoDocumento()).isEqualTo(TipoDocumento.CAJA_MENOR);
            assertThat(provisional.numeroProvisional()).isEqualTo(101L);
            assertThat(provisional.prefijo()).isNull();
            assertThat(provisional.numeroFormateado()).isEqualTo("101");
        }

        assertThat(queryUltimoNumero(TipoDocumento.CAJA_MENOR)).isEqualTo(100L);

        ConsecutivoProvisional ingresoProvisional =
                consecutiveService.consultarSiguienteProvisional(TipoDocumento.INGRESO);
        assertThat(ingresoProvisional.tipoDocumento()).isEqualTo(TipoDocumento.INGRESO);
        assertThat(ingresoProvisional.numeroProvisional()).isEqualTo(1L);
        assertThat(ingresoProvisional.prefijo()).isEqualTo("EDA");
        assertThat(ingresoProvisional.numeroFormateado()).isEqualTo("EDA1");
        assertThat(queryUltimoNumero(TipoDocumento.INGRESO)).isZero();
    }

    @Test
    void tcCon02ShouldAssignContiguousUniqueConsecutivesAcross20ConcurrentThreads() throws Exception {
        OffsetDateTime baselineUpdatedAt = OffsetDateTime.of(2026, 1, 1, 0, 0, 0, 0, ZoneOffset.ofHours(-5));
        int updated = jdbcTemplate.update(
                "UPDATE control_consecutivos SET ultimo_numero = ?, updated_at = ? WHERE tipo_documento = ?",
                100L,
                baselineUpdatedAt,
                TipoDocumento.CAJA_MENOR.name());
        assertThat(updated).isEqualTo(1);
        OffsetDateTime updatedAtBefore = queryUpdatedAt(TipoDocumento.CAJA_MENOR);

        ExecutorService executor = Executors.newFixedThreadPool(CONCURRENT_THREADS);
        CountDownLatch readyLatch = new CountDownLatch(CONCURRENT_THREADS);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<ConsecutivoAsignado>> futures = new ArrayList<>(CONCURRENT_THREADS);

        try {
            for (int i = 0; i < CONCURRENT_THREADS; i++) {
                Callable<ConsecutivoAsignado> worker = () -> {
                    TransactionTemplate requiresNewTx = newRequiresNewTransactionTemplate();
                    readyLatch.countDown();
                    if (!startLatch.await(15, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Timeout esperando señal de arranque concurrente.");
                    }
                    return requiresNewTx.execute(
                            status -> consecutiveService.obtenerSiguienteDefinitivo(TipoDocumento.CAJA_MENOR));
                };
                futures.add(executor.submit(worker));
            }

            assertThat(readyLatch.await(15, TimeUnit.SECONDS))
                    .as("Todos los %d hilos deben estar listos antes del disparo simultaneo", CONCURRENT_THREADS)
                    .isTrue();
            startLatch.countDown();

            List<ConsecutivoAsignado> results = new ArrayList<>(CONCURRENT_THREADS);
            for (Future<ConsecutivoAsignado> future : futures) {
                ConsecutivoAsignado assigned = future.get(30, TimeUnit.SECONDS);
                assertThat(assigned).isNotNull();
                assertThat(assigned.tipoDocumento()).isEqualTo(TipoDocumento.CAJA_MENOR);
                assertThat(assigned.prefijo()).isNull();
                assertThat(assigned.numeroFormateado()).isEqualTo(String.valueOf(assigned.numero()));
                results.add(assigned);
            }

            assertThat(results).hasSize(CONCURRENT_THREADS);

            Set<Long> uniqueNumbers = new HashSet<>();
            for (ConsecutivoAsignado result : results) {
                uniqueNumbers.add(result.numero());
            }
            assertThat(uniqueNumbers).hasSize(CONCURRENT_THREADS);

            List<Long> sortedNumbers = uniqueNumbers.stream().sorted().toList();
            List<Long> expectedRange = LongStream.rangeClosed(101L, 120L).boxed().toList();
            assertThat(sortedNumbers).containsExactlyElementsOf(expectedRange);

            assertThat(queryUltimoNumero(TipoDocumento.CAJA_MENOR)).isEqualTo(120L);
            OffsetDateTime updatedAtAfter = queryUpdatedAt(TipoDocumento.CAJA_MENOR);
            assertThat(updatedAtAfter.toInstant()).isAfter(updatedAtBefore.toInstant());
        } finally {
            shutdownExecutor(executor);
        }
    }

    @Test
    void tcCon03ShouldLeaveZeroPhantomGapsWhenTransactionRollsBack() {
        updateUltimoNumero(TipoDocumento.CAJA_MENOR, 100L);
        TransactionTemplate requiresNewTx = newRequiresNewTransactionTemplate();
        AtomicLong assignedInsideRolledBackTx = new AtomicLong(-1L);

        assertThatThrownBy(() -> requiresNewTx.executeWithoutResult(status -> {
            ConsecutivoAsignado asignado =
                    consecutiveService.obtenerSiguienteDefinitivo(TipoDocumento.CAJA_MENOR);
            assignedInsideRolledBackTx.set(asignado.numero());
            throw new IllegalStateException("Falla simulada post-consecutivo");
        }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Falla simulada post-consecutivo");

        assertThat(assignedInsideRolledBackTx.get()).isEqualTo(101L);
        assertThat(queryUltimoNumero(TipoDocumento.CAJA_MENOR)).isEqualTo(100L);

        ConsecutivoAsignado nextValid = requiresNewTx.execute(
                status -> consecutiveService.obtenerSiguienteDefinitivo(TipoDocumento.CAJA_MENOR));

        assertThat(nextValid).isNotNull();
        assertThat(nextValid.numero()).isEqualTo(101L);
        assertThat(nextValid.numeroFormateado()).isEqualTo("101");
        assertThat(queryUltimoNumero(TipoDocumento.CAJA_MENOR)).isEqualTo(101L);
    }

    @Test
    void shouldRejectObtenerSiguienteDefinitivoOutsideActiveTransactionViaMandatoryPropagation() {
        updateUltimoNumero(TipoDocumento.CAJA_MENOR, 100L);

        assertThatThrownBy(() -> consecutiveService.obtenerSiguienteDefinitivo(TipoDocumento.CAJA_MENOR))
                .isInstanceOf(IllegalTransactionStateException.class);

        assertThat(queryUltimoNumero(TipoDocumento.CAJA_MENOR)).isEqualTo(100L);
    }

    @Test
    void shouldSerializeConcurrentTransactionsWithPessimisticRowLockUntilCommit() throws Exception {
        updateUltimoNumero(TipoDocumento.CAJA_MENOR, 100L);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch txALockedLatch = new CountDownLatch(1);
        CountDownLatch txBInsideTxLatch = new CountDownLatch(1);
        CountDownLatch holdLockLatch = new CountDownLatch(1);
        AtomicBoolean txBCompleted = new AtomicBoolean(false);
        AtomicBoolean txBCompletedWhileTxAHeldLock = new AtomicBoolean(true);

        try {
            Future<ConsecutivoAsignado> futureA = executor.submit(() ->
                    newRequiresNewTransactionTemplate().execute(status -> {
                        ConsecutivoAsignado assignedA =
                                consecutiveService.obtenerSiguienteDefinitivo(TipoDocumento.CAJA_MENOR);
                        txALockedLatch.countDown();
                        try {
                            if (!txBInsideTxLatch.await(10, TimeUnit.SECONDS)) {
                                throw new IllegalStateException(
                                        "La transaccion B no inicio dentro del tiempo esperado.");
                            }
                            // Mantiene el bloqueo FOR UPDATE ~250 ms (< lock_timeout 5s) mientras B espera
                            holdLockLatch.await(250, TimeUnit.MILLISECONDS);
                        } catch (InterruptedException ex) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException(
                                    "Hilo de transaccion A interrumpido durante la prueba de bloqueo.", ex);
                        }
                        txBCompletedWhileTxAHeldLock.set(txBCompleted.get());
                        return assignedA;
                    }));

            assertThat(txALockedLatch.await(10, TimeUnit.SECONDS))
                    .as("La transaccion A debe adquirir el bloqueo FOR UPDATE antes de lanzar B")
                    .isTrue();

            Future<ConsecutivoAsignado> futureB = executor.submit(() ->
                    newRequiresNewTransactionTemplate().execute(status -> {
                        txBInsideTxLatch.countDown();
                        ConsecutivoAsignado assignedB =
                                consecutiveService.obtenerSiguienteDefinitivo(TipoDocumento.CAJA_MENOR);
                        txBCompleted.set(true);
                        return assignedB;
                    }));

            ConsecutivoAsignado resultA = futureA.get(15, TimeUnit.SECONDS);
            ConsecutivoAsignado resultB = futureB.get(15, TimeUnit.SECONDS);

            assertThat(resultA).isNotNull();
            assertThat(resultA.numero()).isEqualTo(101L);
            assertThat(resultA.numeroFormateado()).isEqualTo("101");

            assertThat(resultB).isNotNull();
            assertThat(resultB.numero()).isEqualTo(102L);
            assertThat(resultB.numeroFormateado()).isEqualTo("102");

            assertThat(txBCompletedWhileTxAHeldLock.get())
                    .as("La transaccion B debe permanecer bloqueada en FOR UPDATE hasta el commit de A")
                    .isFalse();
            assertThat(txBCompleted.get()).isTrue();
            assertThat(queryUltimoNumero(TipoDocumento.CAJA_MENOR)).isEqualTo(102L);
        } finally {
            shutdownExecutor(executor);
        }
    }

    private TransactionTemplate newRequiresNewTransactionTemplate() {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return template;
    }

    private void updateUltimoNumero(TipoDocumento tipoDocumento, long ultimoNumero) {
        int updated = jdbcTemplate.update(
                "UPDATE control_consecutivos SET ultimo_numero = ? WHERE tipo_documento = ?",
                ultimoNumero,
                tipoDocumento.name());
        assertThat(updated).isEqualTo(1);
    }

    private long queryUltimoNumero(TipoDocumento tipoDocumento) {
        Long value = jdbcTemplate.queryForObject(
                "SELECT ultimo_numero FROM control_consecutivos WHERE tipo_documento = ?",
                Long.class,
                tipoDocumento.name());
        assertThat(value).isNotNull();
        return value;
    }

    private OffsetDateTime queryUpdatedAt(TipoDocumento tipoDocumento) {
        OffsetDateTime value = jdbcTemplate.queryForObject(
                "SELECT updated_at FROM control_consecutivos WHERE tipo_documento = ?",
                (rs, rowNum) -> rs.getObject("updated_at", OffsetDateTime.class),
                tipoDocumento.name());
        assertThat(value).isNotNull();
        return value;
    }

    private void shutdownExecutor(ExecutorService executor) {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException ex) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
