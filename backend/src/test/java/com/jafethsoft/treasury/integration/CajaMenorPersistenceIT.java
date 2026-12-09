package com.jafethsoft.treasury.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jafethsoft.shared.config.TimeConfig;
import com.jafethsoft.shared.infrastructure.flyway.SafeTestFlywayCleanGuard;
import com.jafethsoft.treasury.domain.Egreso;
import com.jafethsoft.treasury.domain.EgresoFiltro;
import com.jafethsoft.treasury.domain.EgresoPageResult;
import com.jafethsoft.treasury.domain.EgresoRepositoryPort;
import com.jafethsoft.treasury.domain.EgresoSort;
import com.jafethsoft.treasury.domain.EstadoEgreso;
import com.jafethsoft.treasury.domain.LockedEgresoState;
import com.jafethsoft.treasury.domain.NuevoEgresoData;
import com.jafethsoft.treasury.infrastructure.persistence.CajaMenorEntity;
import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Pruebas de integracion reales sobre PostgreSQL 16.3 ({@code jafethsoft_test}) para el modulo
 * {@code treasury} (E4.1): validacion de esquema Hibernate 7 ({@code ddl-auto=validate}) sobre
 * {@link CajaMenorEntity}, persistencia parametrizada {@code caja_menor}, filtros y ordenamientos
 * {@code DEC-IMPL-17}, bloqueo pesimista {@code FOR UPDATE}, {@code Propagation.MANDATORY} y
 * proteccion de inmutabilidad en base de datos ({@code trg_caja_menor_proteger_inmutabilidad}).
 *
 * <p>No se anota con {@code @Transactional} para ejercitar transacciones reales e independientes.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CajaMenorPersistenceIT {

    private static final ZoneOffset BOGOTA_OFFSET = ZoneOffset.ofHours(-5);

    private final EgresoRepositoryPort egresoRepositoryPort;
    private final EntityManagerFactory entityManagerFactory;
    private final PlatformTransactionManager transactionManager;
    private final JdbcTemplate jdbcTemplate;
    private final Flyway flyway;
    private final SafeTestFlywayCleanGuard safeTestFlywayCleanGuard;

    private long sellerUserId;
    private long adminUserId;

    @Autowired
    CajaMenorPersistenceIT(
            EgresoRepositoryPort egresoRepositoryPort,
            EntityManagerFactory entityManagerFactory,
            PlatformTransactionManager transactionManager,
            JdbcTemplate jdbcTemplate,
            Flyway flyway,
            SafeTestFlywayCleanGuard safeTestFlywayCleanGuard) {
        this.egresoRepositoryPort = egresoRepositoryPort;
        this.entityManagerFactory = entityManagerFactory;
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

        adminUserId = insertSyntheticUser("01", "ADM_TRES", "ADMINISTRADOR TESORERIA");
        sellerUserId = insertSyntheticUser("03", "VEND_TRES", "VENDEDOR CAJA MENOR");
    }

    @AfterAll
    void cleanUpTestDatabase() {
        safeTestFlywayCleanGuard.cleanAndMigrateTestDatabase(flyway);
    }

    @Test
    void shouldValidateHibernateSchemaAndPersistAndFindEgresoWithExactNumericAndBogotaOffset() {
        // Verifica que Hibernate 7 registro y valido CajaMenorEntity con ddl-auto=validate
        assertThat(entityManagerFactory.getMetamodel().entity(CajaMenorEntity.class).getName())
                .isEqualTo("CajaMenorEntity");

        OffsetDateTime utcWithNanos = OffsetDateTime.of(2026, 11, 27, 20, 30, 15, 123_456_789, ZoneOffset.UTC);
        OffsetDateTime expectedBogotaMicros = utcWithNanos
                .atZoneSameInstant(TimeConfig.BOGOTA_ZONE)
                .toOffsetDateTime()
                .withNano(123_456_000);

        Egreso insertedOne = newRequiresNewTx().execute(status -> egresoRepositoryPort.insert(
                new NuevoEgresoData(
                        1L,
                        "PAPELERIA DEL NORTE",
                        new BigDecimal("1500.50"),
                        "Compra de resmas de papel",
                        utcWithNanos,
                        "MIL QUINIENTOS UN PESOS M/L",
                        sellerUserId,
                        utcWithNanos)));

        Egreso insertedTwo = newRequiresNewTx().execute(status -> egresoRepositoryPort.insert(
                new NuevoEgresoData(
                        2L,
                        "MENSAJERIA EXPRESS",
                        new BigDecimal("1000"),
                        "Envio urgente de factura",
                        OffsetDateTime.of(2026, 11, 27, 16, 0, 0, 0, BOGOTA_OFFSET),
                        "MIL PESOS M/L",
                        sellerUserId,
                        OffsetDateTime.of(2026, 11, 27, 16, 0, 0, 0, BOGOTA_OFFSET))));

        assertThat(insertedOne).isNotNull();
        assertThat(insertedTwo).isNotNull();

        Egreso loadedOne = egresoRepositoryPort.findByNumero(1L).orElseThrow();
        assertThat(loadedOne.id()).isEqualTo(insertedOne.id());
        assertThat(loadedOne.numero()).isEqualTo(1L);
        assertThat(loadedOne.nombre()).isEqualTo("PAPELERIA DEL NORTE");
        assertThat(loadedOne.valor().scale()).isEqualTo(2);
        assertThat(loadedOne.valor().toPlainString()).isEqualTo("1500.50");
        assertThat(loadedOne.concepto()).isEqualTo("Compra de resmas de papel");
        assertThat(loadedOne.letras()).isEqualTo("MIL QUINIENTOS UN PESOS M/L");
        assertThat(loadedOne.estado()).isEqualTo(EstadoEgreso.ACTIVO);
        assertThat(loadedOne.anulacion()).isNull();
        assertThat(loadedOne.creadoPor().id()).isEqualTo(sellerUserId);
        assertThat(loadedOne.creadoPor().codigo()).isEqualTo("VEND_TRES");
        assertThat(loadedOne.creadoPor().nombre()).isEqualTo("VENDEDOR CAJA MENOR");
        assertThat(loadedOne.fecha().getOffset()).isEqualTo(BOGOTA_OFFSET);
        assertThat(loadedOne.fecha()).isEqualTo(expectedBogotaMicros);
        assertThat(loadedOne.creadoEn().getOffset()).isEqualTo(BOGOTA_OFFSET);
        assertThat(loadedOne.creadoEn()).isEqualTo(expectedBogotaMicros);

        Egreso loadedTwo = egresoRepositoryPort.findByNumero(2L).orElseThrow();
        assertThat(loadedTwo.valor().scale()).isEqualTo(2);
        assertThat(loadedTwo.valor().toPlainString()).isEqualTo("1000.00");

        assertThat(egresoRepositoryPort.findByNumero(999_999L)).isEmpty();
    }

    @Test
    void shouldFilterByAllCriteriaEscapeLikeSafelySortAndComputeTotalValorActivo() {
        // #1: borde de medianoche 27 nov (23:30-05:00 = 28 nov 04:30Z), ACTIVO, valor 2000.00
        OffsetDateTime nov27Late = OffsetDateTime.of(2026, 11, 27, 23, 30, 0, 0, BOGOTA_OFFSET);
        // #2: 28 nov 00:15-05:00, ACTIVO, nombre con caracteres especiales %, _, \, valor 5000.50
        OffsetDateTime nov28Early = OffsetDateTime.of(2026, 11, 28, 0, 15, 0, 0, BOGOTA_OFFSET);
        // #3: 28 nov 00:15-05:00 (misma fecha que #2 para probar desempate cm.numero DESC), ACTIVO, valor 5000.50
        // #4: 28 nov 14:00-05:00, ANULADO, valor 9000.00 (no debe sumar en totalValorActivo)
        OffsetDateTime nov28Afternoon = OffsetDateTime.of(2026, 11, 28, 14, 0, 0, 0, BOGOTA_OFFSET);
        // #5: 29 nov 09:00-05:00, ACTIVO, nombre similar sin especiales para validar escape literal, valor 1000.00
        OffsetDateTime nov29Morning = OffsetDateTime.of(2026, 11, 29, 9, 0, 0, 0, BOGOTA_OFFSET);

        insertEgreso(1L, "PROVEEDOR MEDIANOCHE", new BigDecimal("2000.00"), "Turno nocturno", nov27Late);
        insertEgreso(2L, "DESCUENTO 100%_TEST\\OK", new BigDecimal("5000.50"), "Ajuste especial", nov28Early);
        insertEgreso(3L, "SERVICIOS GENERALES", new BigDecimal("5000.50"), "Aseo oficina", nov28Early);
        Egreso egreso4 = insertEgreso(4L, "EGRESO ANULADO PRUEBA", new BigDecimal("9000.00"), "Error", nov28Afternoon);
        insertEgreso(5L, "DESCUENTO 1000XTEST OK", new BigDecimal("1000.00"), "No debe empatar escape", nov29Morning);

        Boolean annulled = newRequiresNewTx().execute(status ->
                egresoRepositoryPort.markAsAnnulled(
                        egreso4.id(), adminUserId, nov28Afternoon.plusMinutes(5), "Registro duplicado"));
        assertThat(annulled).isTrue();

        // 1. Sin filtros: 5 elementos, totalValorActivo = 2000.00 + 5000.50 + 5000.50 + 1000.00 = 13001.00
        EgresoPageResult allPage = egresoRepositoryPort.findPage(
                new EgresoFiltro(null, null, null, null, null, 0, 20, EgresoSort.NUMERO_DESC));
        assertThat(allPage.totalElements()).isEqualTo(5L);
        assertThat(allPage.totalPages()).isEqualTo(1);
        assertThat(allPage.totalValorActivo()).isEqualTo(new BigDecimal("13001.00"));
        assertThat(allPage.content()).extracting(Egreso::numero).containsExactly(5L, 4L, 3L, 2L, 1L);

        // 2. Filtro exacto por numero
        EgresoPageResult byNumero = egresoRepositoryPort.findPage(
                new EgresoFiltro(2L, null, null, null, null, 0, 20, EgresoSort.NUMERO_DESC));
        assertThat(byNumero.totalElements()).isEqualTo(1L);
        assertThat(byNumero.content()).extracting(Egreso::numero).containsExactly(2L);
        assertThat(byNumero.totalValorActivo()).isEqualTo(new BigDecimal("5000.50"));

        // 3. Filtro por estado ACTIVO vs ANULADO
        EgresoPageResult onlyActive = egresoRepositoryPort.findPage(
                new EgresoFiltro(null, null, EstadoEgreso.ACTIVO, null, null, 0, 20, EgresoSort.NUMERO_ASC));
        assertThat(onlyActive.totalElements()).isEqualTo(4L);
        assertThat(onlyActive.content()).extracting(Egreso::numero).containsExactly(1L, 2L, 3L, 5L);
        assertThat(onlyActive.totalValorActivo()).isEqualTo(new BigDecimal("13001.00"));

        EgresoPageResult onlyAnnulled = egresoRepositoryPort.findPage(
                new EgresoFiltro(null, null, EstadoEgreso.ANULADO, null, null, 0, 20, EgresoSort.NUMERO_DESC));
        assertThat(onlyAnnulled.totalElements()).isEqualTo(1L);
        assertThat(onlyAnnulled.content()).extracting(Egreso::numero).containsExactly(4L);
        assertThat(onlyAnnulled.totalValorActivo().scale()).isEqualTo(2);
        assertThat(onlyAnnulled.totalValorActivo()).isEqualTo(new BigDecimal("0.00"));

        // 4. Filtro por nombre con caracteres especiales %, _, \ (case-insensitive) y payload SQLi
        EgresoPageResult escapedMatch = egresoRepositoryPort.findPage(
                new EgresoFiltro(null, "100%_test\\ok", null, null, null, 0, 20, EgresoSort.NUMERO_DESC));
        assertThat(escapedMatch.totalElements()).isEqualTo(1L);
        assertThat(escapedMatch.content()).extracting(Egreso::numero).containsExactly(2L);

        EgresoPageResult sqliSearch = egresoRepositoryPort.findPage(
                new EgresoFiltro(null, "' OR 1=1 --", null, null, null, 0, 20, EgresoSort.NUMERO_DESC));
        assertThat(sqliSearch.totalElements()).isZero();
        assertThat(sqliSearch.totalPages()).isZero();
        assertThat(sqliSearch.content()).isEmpty();
        assertThat(sqliSearch.totalValorActivo()).isEqualTo(new BigDecimal("0.00"));

        // 5. Rango semiabierto en borde de medianoche America/Bogota
        EgresoPageResult onlyNov27 = egresoRepositoryPort.findPage(
                new EgresoFiltro(null, null, null, LocalDate.of(2026, 11, 27), LocalDate.of(2026, 11, 27),
                        0, 20, EgresoSort.NUMERO_DESC));
        assertThat(onlyNov27.content()).extracting(Egreso::numero).containsExactly(1L);
        assertThat(onlyNov27.totalValorActivo()).isEqualTo(new BigDecimal("2000.00"));

        EgresoPageResult onlyNov28 = egresoRepositoryPort.findPage(
                new EgresoFiltro(null, null, null, LocalDate.of(2026, 11, 28), LocalDate.of(2026, 11, 28),
                        0, 20, EgresoSort.NUMERO_ASC));
        assertThat(onlyNov28.content()).extracting(Egreso::numero).containsExactly(2L, 3L, 4L);
        assertThat(onlyNov28.totalValorActivo()).isEqualTo(new BigDecimal("10001.00"));

        // 6. Todos los 6 ordenamientos de la whitelist + desempate determinista cm.numero DESC
        assertThat(egresoRepositoryPort.findPage(
                new EgresoFiltro(null, null, null, null, null, 0, 20, EgresoSort.NUMERO_ASC))
                .content()).extracting(Egreso::numero).containsExactly(1L, 2L, 3L, 4L, 5L);

        assertThat(egresoRepositoryPort.findPage(
                new EgresoFiltro(null, null, null, null, null, 0, 20, EgresoSort.FECHA_DESC))
                .content()).extracting(Egreso::numero).containsExactly(5L, 4L, 3L, 2L, 1L);

        assertThat(egresoRepositoryPort.findPage(
                new EgresoFiltro(null, null, null, null, null, 0, 20, EgresoSort.FECHA_ASC))
                .content()).extracting(Egreso::numero).containsExactly(1L, 3L, 2L, 4L, 5L);

        assertThat(egresoRepositoryPort.findPage(
                new EgresoFiltro(null, null, null, null, null, 0, 20, EgresoSort.VALOR_DESC))
                .content()).extracting(Egreso::numero).containsExactly(4L, 3L, 2L, 1L, 5L);

        assertThat(egresoRepositoryPort.findPage(
                new EgresoFiltro(null, null, null, null, null, 0, 20, EgresoSort.VALOR_ASC))
                .content()).extracting(Egreso::numero).containsExactly(5L, 1L, 3L, 2L, 4L);

        // 7. Paginacion determinista (size = 2 sobre 5 elementos -> 3 paginas, mismo totalValorActivo)
        EgresoPageResult page0 = egresoRepositoryPort.findPage(
                new EgresoFiltro(null, null, null, null, null, 0, 2, EgresoSort.NUMERO_DESC));
        EgresoPageResult page1 = egresoRepositoryPort.findPage(
                new EgresoFiltro(null, null, null, null, null, 1, 2, EgresoSort.NUMERO_DESC));
        EgresoPageResult page2 = egresoRepositoryPort.findPage(
                new EgresoFiltro(null, null, null, null, null, 2, 2, EgresoSort.NUMERO_DESC));

        assertThat(page0.totalPages()).isEqualTo(3);
        assertThat(page0.content()).extracting(Egreso::numero).containsExactly(5L, 4L);
        assertThat(page1.content()).extracting(Egreso::numero).containsExactly(3L, 2L);
        assertThat(page2.content()).extracting(Egreso::numero).containsExactly(1L);
        assertThat(page0.totalValorActivo()).isEqualTo(new BigDecimal("13001.00"));
        assertThat(page1.totalValorActivo()).isEqualTo(new BigDecimal("13001.00"));
        assertThat(page2.totalValorActivo()).isEqualTo(new BigDecimal("13001.00"));
    }

    @Test
    void shouldEnforceMandatoryPropagationAndAnnulPreservingAllNineOriginalFields() {
        OffsetDateTime createdAt = OffsetDateTime.of(2026, 11, 27, 11, 0, 0, 0, BOGOTA_OFFSET);

        // Propagation.MANDATORY fuera de transaccion debe fallar
        assertThatThrownBy(() -> egresoRepositoryPort.insert(
                new NuevoEgresoData(10L, "Sin Tx", new BigDecimal("1500.00"), "Prueba", createdAt,
                        "MIL QUINIENTOS PESOS M/L", sellerUserId, createdAt)))
                .isInstanceOf(IllegalTransactionStateException.class);

        assertThatThrownBy(() -> egresoRepositoryPort.lockByNumeroForUpdate(10L))
                .isInstanceOf(IllegalTransactionStateException.class);

        assertThatThrownBy(() -> egresoRepositoryPort.markAsAnnulled(1L, adminUserId, createdAt, "Motivo"))
                .isInstanceOf(IllegalTransactionStateException.class);

        Egreso beforeAnnulment = insertEgreso(10L, "FERRETERIA CENTRAL", new BigDecimal("45500.25"),
                "Repuestos de cerradura", createdAt);

        OffsetDateTime annulledAt = createdAt.plusMinutes(12);
        Boolean firstAnnul = newRequiresNewTx().execute(status -> {
            LockedEgresoState locked = egresoRepositoryPort.lockByNumeroForUpdate(10L).orElseThrow();
            assertThat(locked.id()).isEqualTo(beforeAnnulment.id());
            assertThat(locked.numero()).isEqualTo(10L);
            assertThat(locked.estado()).isEqualTo(EstadoEgreso.ACTIVO);
            assertThat(locked.creadoEn()).isEqualTo(beforeAnnulment.creadoEn());

            return egresoRepositoryPort.markAsAnnulled(
                    locked.id(), adminUserId, annulledAt, "  Error en el valor digitado  ");
        });
        assertThat(firstAnnul).isTrue();

        Egreso afterAnnulment = egresoRepositoryPort.findByNumero(10L).orElseThrow();
        // 100 % conservacion de los 9 campos originales
        assertThat(afterAnnulment.id()).isEqualTo(beforeAnnulment.id());
        assertThat(afterAnnulment.numero()).isEqualTo(beforeAnnulment.numero());
        assertThat(afterAnnulment.nombre()).isEqualTo(beforeAnnulment.nombre());
        assertThat(afterAnnulment.valor()).isEqualTo(beforeAnnulment.valor());
        assertThat(afterAnnulment.concepto()).isEqualTo(beforeAnnulment.concepto());
        assertThat(afterAnnulment.fecha()).isEqualTo(beforeAnnulment.fecha());
        assertThat(afterAnnulment.letras()).isEqualTo(beforeAnnulment.letras());
        assertThat(afterAnnulment.creadoPor()).isEqualTo(beforeAnnulment.creadoPor());
        assertThat(afterAnnulment.creadoEn()).isEqualTo(beforeAnnulment.creadoEn());

        assertThat(afterAnnulment.estado()).isEqualTo(EstadoEgreso.ANULADO);
        assertThat(afterAnnulment.anulacion()).isNotNull();
        assertThat(afterAnnulment.anulacion().anuladoPor().id()).isEqualTo(adminUserId);
        assertThat(afterAnnulment.anulacion().anuladoPor().codigo()).isEqualTo("ADM_TRES");
        assertThat(afterAnnulment.anulacion().anuladoPor().nombre()).isEqualTo("ADMINISTRADOR TESORERIA");
        assertThat(afterAnnulment.anulacion().anuladoEn()).isEqualTo(annulledAt);
        assertThat(afterAnnulment.anulacion().anuladoEn().getOffset()).isEqualTo(BOGOTA_OFFSET);
        assertThat(afterAnnulment.anulacion().anuladoEn()).isAfterOrEqualTo(afterAnnulment.creadoEn());
        assertThat(afterAnnulment.anulacion().motivo()).isEqualTo("Error en el valor digitado");

        // Segundo intento de markAsAnnulled retorna false sin error ni mutacion
        Boolean secondAnnul = newRequiresNewTx().execute(status ->
                egresoRepositoryPort.markAsAnnulled(
                        beforeAnnulment.id(), sellerUserId, annulledAt.plusMinutes(5), "Intento duplicado"));
        assertThat(secondAnnul).isFalse();

        Egreso unchanged = egresoRepositoryPort.findByNumero(10L).orElseThrow();
        assertThat(unchanged).isEqualTo(afterAnnulment);
    }

    @Test
    void shouldSerializeConcurrentLockByNumeroForUpdateUntilTx1Commits() throws Exception {
        OffsetDateTime createdAt = OffsetDateTime.of(2026, 11, 27, 13, 0, 0, 0, BOGOTA_OFFSET);
        insertEgreso(50L, "CONCURRENCIA BLOQUEO", new BigDecimal("12000.00"), "Prueba FOR UPDATE", createdAt);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch tx1LockedLatch = new CountDownLatch(1);
        CountDownLatch tx2StartedLatch = new CountDownLatch(1);
        CountDownLatch holdLockLatch = new CountDownLatch(1);
        AtomicBoolean tx2Completed = new AtomicBoolean(false);
        AtomicBoolean tx2CompletedWhileTx1HeldLock = new AtomicBoolean(true);

        try {
            Future<Boolean> futureTx1 = executor.submit(() -> newRequiresNewTx().execute(status -> {
                LockedEgresoState locked = egresoRepositoryPort.lockByNumeroForUpdate(50L).orElseThrow();
                assertThat(locked.estado()).isEqualTo(EstadoEgreso.ACTIVO);
                tx1LockedLatch.countDown();
                try {
                    if (!tx2StartedLatch.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Tx2 no inicio dentro del tiempo esperado.");
                    }
                    // Mantiene el bloqueo FOR UPDATE ~250 ms (< lock_timeout 5s) mientras Tx2 espera
                    holdLockLatch.await(250, TimeUnit.MILLISECONDS);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Tx1 interrumpida durante la prueba de bloqueo.", ex);
                }
                tx2CompletedWhileTx1HeldLock.set(tx2Completed.get());
                return egresoRepositoryPort.markAsAnnulled(
                        locked.id(), adminUserId, createdAt.plusMinutes(2), "Anulacion concurrente ganadora");
            }));

            assertThat(tx1LockedLatch.await(10, TimeUnit.SECONDS))
                    .as("Tx1 debe adquirir el bloqueo FOR UPDATE antes de iniciar Tx2")
                    .isTrue();

            Future<LockedEgresoState> futureTx2 = executor.submit(() -> newRequiresNewTx().execute(status -> {
                tx2StartedLatch.countDown();
                LockedEgresoState stateSeenByTx2 = egresoRepositoryPort.lockByNumeroForUpdate(50L).orElseThrow();
                tx2Completed.set(true);
                return stateSeenByTx2;
            }));

            Boolean tx1Annulled = futureTx1.get(15, TimeUnit.SECONDS);
            LockedEgresoState tx2SeenState = futureTx2.get(15, TimeUnit.SECONDS);

            assertThat(tx1Annulled).isTrue();
            assertThat(tx2CompletedWhileTx1HeldLock.get())
                    .as("Tx2 debe permanecer bloqueada en FOR UPDATE hasta el COMMIT de Tx1")
                    .isFalse();
            assertThat(tx2Completed.get()).isTrue();
            assertThat(tx2SeenState.estado()).isEqualTo(EstadoEgreso.ANULADO);
        } finally {
            shutdownExecutor(executor);
        }
    }

    @Test
    void shouldEnforceDatabaseImmutabilityTriggerAgainstDirectUpdatesAndReAnnulment() {
        OffsetDateTime createdAt = OffsetDateTime.of(2026, 11, 27, 14, 0, 0, 0, BOGOTA_OFFSET);
        Egreso egreso = insertEgreso(60L, "INMUTABLE DB", new BigDecimal("8500.00"), "Compra original", createdAt);

        // Intento de mutar campo original 'valor' debe fallar con SQLSTATE 23514 (trigger V2)
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE caja_menor SET valor = ? WHERE numero = ?",
                new BigDecimal("9900.00"),
                60L))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(ex -> assertThat(extractSqlState(ex)).isEqualTo("23514"));

        // Anulacion legitima ACTIVO -> ANULADO
        Boolean annulled = newRequiresNewTx().execute(status ->
                egresoRepositoryPort.markAsAnnulled(
                        egreso.id(), adminUserId, createdAt.plusMinutes(3), "Anulacion definitiva"));
        assertThat(annulled).isTrue();

        // Intento de re-anular o modificar auditoria sobre registro ANULADO debe fallar con SQLSTATE 23514
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE caja_menor SET motivo_anulacion = ? WHERE numero = ?",
                "Motivo alterado",
                60L))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(ex -> assertThat(extractSqlState(ex)).isEqualTo("23514"));

        // Intento de reactivar ANULADO -> ACTIVO debe fallar con SQLSTATE 23514
        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                UPDATE caja_menor
                SET estado = 'ACTIVO',
                    anulado_por = NULL,
                    anulado_en = NULL,
                    motivo_anulacion = NULL
                WHERE numero = ?
                """,
                60L))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(ex -> assertThat(extractSqlState(ex)).isEqualTo("23514"));
    }

    private Egreso insertEgreso(
            long numero,
            String nombre,
            BigDecimal valor,
            String concepto,
            OffsetDateTime fecha) {
        Egreso inserted = newRequiresNewTx().execute(status -> egresoRepositoryPort.insert(
                new NuevoEgresoData(
                        numero,
                        nombre,
                        valor,
                        concepto,
                        fecha,
                        "VALOR EN LETRAS #" + numero,
                        sellerUserId,
                        fecha)));
        assertThat(inserted).isNotNull();
        return inserted;
    }

    private long insertSyntheticUser(String perfilCodigo, String codigo, String nombre) {
        Long perfilId = jdbcTemplate.queryForObject(
                "SELECT id FROM perfiles WHERE codigo = ?",
                Long.class,
                perfilCodigo);
        assertThat(perfilId).isNotNull();

        String syntheticPasswordHash = "{noop}" + "x".repeat(60);
        Long userId = jdbcTemplate.queryForObject(
                """
                INSERT INTO usuarios (codigo, nombre, password_hash, perfil_id)
                VALUES (?, ?, ?, ?)
                RETURNING id
                """,
                Long.class,
                codigo,
                nombre,
                syntheticPasswordHash,
                perfilId);
        assertThat(userId).isNotNull();
        return userId;
    }

    private TransactionTemplate newRequiresNewTx() {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return template;
    }

    private static String extractSqlState(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof SQLException sqlEx && sqlEx.getSQLState() != null) {
                return sqlEx.getSQLState();
            }
            current = current.getCause();
        }
        return null;
    }

    private static void shutdownExecutor(ExecutorService executor) {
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
