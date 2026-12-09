package com.jafethsoft.treasury.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.jafethsoft.shared.application.ConsecutiveService;
import com.jafethsoft.shared.application.MoneyFormatter;
import com.jafethsoft.shared.application.NumberToWordsService;
import com.jafethsoft.shared.config.TimeConfig;
import com.jafethsoft.shared.domain.ConsecutiveControlPort;
import com.jafethsoft.shared.domain.ConsecutivoAsignado;
import com.jafethsoft.shared.domain.ConsecutivoEstado;
import com.jafethsoft.shared.domain.ConsecutivoProvisional;
import com.jafethsoft.shared.domain.TipoDocumento;
import com.jafethsoft.shared.domain.exception.BusinessConflictException;
import com.jafethsoft.shared.domain.exception.ResourceNotFoundException;
import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import com.jafethsoft.treasury.domain.AnulacionInfo;
import com.jafethsoft.treasury.domain.Egreso;
import com.jafethsoft.treasury.domain.EgresoFiltro;
import com.jafethsoft.treasury.domain.EgresoPageResult;
import com.jafethsoft.treasury.domain.EgresoRepositoryPort;
import com.jafethsoft.treasury.domain.EgresoSort;
import com.jafethsoft.treasury.domain.EstadoEgreso;
import com.jafethsoft.treasury.domain.LockedEgresoState;
import com.jafethsoft.treasury.domain.NuevoEgresoData;
import com.jafethsoft.treasury.domain.UsuarioResumen;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

/**
 * Pruebas unitarias exhaustivas de {@link EgresoService} (E4.2, ADR-003, ADR-007, ADR-008, DEC-IMPL-17).
 * Utiliza dobles de prueba limpios en memoria + instancias reales de {@link ConsecutiveService},
 * {@link NumberToWordsService} y {@link TreasuryAuditLogger}.
 */
class EgresoServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-11-27T19:40:00.123456789Z");
    private static final ZoneOffset BOGOTA_OFFSET = ZoneOffset.ofHours(-5);
    private static final OffsetDateTime EXPECTED_BOGOTA_NOW =
            OffsetDateTime.of(2026, 11, 27, 14, 40, 0, 123_456_000, BOGOTA_OFFSET);

    private static final UsuarioResumen SELLER = new UsuarioResumen(3L, "003", "VENDEDOR DEMO");
    private static final UsuarioResumen ADMIN = new UsuarioResumen(1L, "001", "ADMINISTRADOR PRINCIPAL");

    private FakeConsecutiveControlPort consecutiveControlPort;
    private FakeEgresoRepositoryPort egresoRepositoryPort;
    private RecordingNumberToWordsService numberToWordsService;
    private List<String> callOrder;
    private EgresoService egresoService;
    private Logger auditLog;
    private ListAppender<ILoggingEvent> auditAppender;

    @BeforeEach
    void setUp() {
        callOrder = new ArrayList<>();
        consecutiveControlPort = new FakeConsecutiveControlPort(1001L, callOrder);
        egresoRepositoryPort = new FakeEgresoRepositoryPort(callOrder);
        numberToWordsService = new RecordingNumberToWordsService(new MoneyFormatter(), callOrder);
        Clock fixedClock = Clock.fixed(FIXED_INSTANT, TimeConfig.BOGOTA_ZONE);

        ConsecutiveService consecutiveService = new ConsecutiveService(consecutiveControlPort, fixedClock);
        TreasuryAuditLogger auditLogger = new TreasuryAuditLogger();
        egresoService = new EgresoService(
                egresoRepositoryPort,
                consecutiveService,
                numberToWordsService,
                auditLogger,
                fixedClock);

        auditLog = (Logger) LoggerFactory.getLogger(TreasuryAuditLogger.class);
        auditAppender = new ListAppender<>();
        auditAppender.start();
        auditLog.addAppender(auditAppender);
    }

    @AfterEach
    void tearDown() {
        auditLog.detachAppender(auditAppender);
    }

    @Test
    void consultarSiguienteNumeroProvisionalShouldDelegateToConsecutiveServiceWithoutLocking() {
        ConsecutivoProvisional provisional = egresoService.consultarSiguienteNumeroProvisional();

        assertThat(provisional.tipoDocumento()).isEqualTo(TipoDocumento.CAJA_MENOR);
        assertThat(provisional.numeroProvisional()).isEqualTo(1002L);
        assertThat(consecutiveControlPort.lockAndIncrementCalls).isZero();
        assertThat(consecutiveControlPort.ultimoNumero).isEqualTo(1001L);
    }

    @Test
    void crearEgresoShouldComputeWordsBeforeLockPersistExactValueAndEmitAudit() {
        EgresoCreadoResult result = egresoService.crearEgreso(new CrearEgresoCommand(
                "  PAPELERIA CENTRAL S.A.S.  ",
                new BigDecimal("45000.00"),
                "  COMPRA DE RESMAS DE PAPEL  ",
                1002L,
                3L,
                "003",
                "127.0.0.1"));

        assertThat(result.numeroCambioRespectoProvisional()).isFalse();
        assertThat(result.egreso().numero()).isEqualTo(1002L);
        assertThat(result.egreso().nombre()).isEqualTo("PAPELERIA CENTRAL S.A.S.");
        assertThat(result.egreso().valor()).isEqualTo(new BigDecimal("45000.00"));
        assertThat(result.egreso().valor().scale()).isEqualTo(2);
        assertThat(result.egreso().letras()).isEqualTo("CUARENTA Y CINCO MIL PESOS M/L");
        assertThat(result.egreso().fecha()).isEqualTo(EXPECTED_BOGOTA_NOW);
        assertThat(result.egreso().creadoEn()).isEqualTo(EXPECTED_BOGOTA_NOW);
        assertThat(result.egreso().estado()).isEqualTo(EstadoEgreso.ACTIVO);
        assertThat(result.egreso().anulacion()).isNull();

        // Verifica orden estricto: letras ANTES de lockAndIncrement, y luego insert
        assertThat(callOrder).containsExactly("numberToWords", "lockAndIncrement", "insert");

        assertThat(auditAppender.list).hasSize(1);
        assertThat(auditAppender.list.getFirst().getFormattedMessage())
                .contains("TREASURY_EVENT=EGRESO_CREATED")
                .contains("numero=1002")
                .contains("valor=45000.00")
                .contains("numeroCambioProvisional=false");
    }

    @Test
    void crearEgresoShouldDetectChangedProvisionalPreserveHalfUpExactScaleAndSupportNullProvisional() {
        EgresoCreadoResult changed = egresoService.crearEgreso(new CrearEgresoCommand(
                "PROVEEDOR FRACCION",
                new BigDecimal("1500.50"),
                "AJUSTE CON CENTAVOS",
                1001L,
                3L,
                "003",
                "10.0.0.2"));

        assertThat(changed.numeroCambioRespectoProvisional()).isTrue();
        assertThat(changed.egreso().numero()).isEqualTo(1002L);
        assertThat(changed.egreso().valor().toPlainString()).isEqualTo("1500.50");
        assertThat(changed.egreso().letras()).isEqualTo("MIL QUINIENTOS UN PESOS M/L");

        EgresoCreadoResult withoutProvisional = egresoService.crearEgreso(new CrearEgresoCommand(
                "PROVEEDOR SIN PROVISIONAL",
                new BigDecimal("1000"),
                "MINIMO COP",
                null,
                3L,
                "003",
                "10.0.0.2"));

        assertThat(withoutProvisional.numeroCambioRespectoProvisional()).isFalse();
        assertThat(withoutProvisional.egreso().numero()).isEqualTo(1003L);
        assertThat(withoutProvisional.egreso().valor().toPlainString()).isEqualTo("1000.00");
        assertThat(withoutProvisional.egreso().letras()).isEqualTo("MIL PESOS M/L");
    }

    @Test
    void crearEgresoShouldRejectInvalidInputsBeforeAcquiringConsecutiveLock() {
        List<CrearEgresoCommand> invalidCommands = List.of(
                new CrearEgresoCommand("Beneficiario", new BigDecimal("999.99"), "Concepto", 1002L, 3L, "003", "127.0.0.1"),
                new CrearEgresoCommand("Beneficiario", new BigDecimal("1500.555"), "Concepto", 1002L, 3L, "003", "127.0.0.1"),
                new CrearEgresoCommand("Beneficiario", new BigDecimal("999999999999.01"), "Concepto", 1002L, 3L, "003", "127.0.0.1"),
                new CrearEgresoCommand("Beneficiario", new BigDecimal("1E+50000000"), "Concepto", 1002L, 3L, "003", "127.0.0.1"),
                new CrearEgresoCommand("   ", new BigDecimal("2000.00"), "Concepto", 1002L, 3L, "003", "127.0.0.1"),
                new CrearEgresoCommand("Nombre\nInvalido", new BigDecimal("2000.00"), "Concepto", 1002L, 3L, "003", "127.0.0.1"),
                new CrearEgresoCommand("A".repeat(256), new BigDecimal("2000.00"), "Concepto", 1002L, 3L, "003", "127.0.0.1"),
                new CrearEgresoCommand("Beneficiario", new BigDecimal("2000.00"), "\u3000", 1002L, 3L, "003", "127.0.0.1"),
                new CrearEgresoCommand("Beneficiario", new BigDecimal("2000.00"), "Concepto\u0000", 1002L, 3L, "003", "127.0.0.1"),
                new CrearEgresoCommand("Beneficiario", new BigDecimal("2000.00"), "Concepto", 0L, 3L, "003", "127.0.0.1"),
                new CrearEgresoCommand("Beneficiario", new BigDecimal("2000.00"), "Concepto", 1002L, 0L, "003", "127.0.0.1"));

        assertThatThrownBy(() -> egresoService.crearEgreso(null))
                .isInstanceOf(ValidationDomainException.class);

        for (CrearEgresoCommand cmd : invalidCommands) {
            assertThatThrownBy(() -> egresoService.crearEgreso(cmd))
                    .isInstanceOf(ValidationDomainException.class);
        }

        // Ningun intento invalido debe tocar control_consecutivos ni insertar en caja_menor
        assertThat(consecutiveControlPort.lockAndIncrementCalls).isZero();
        assertThat(egresoRepositoryPort.insertCalls).isZero();
        assertThat(auditAppender.list).isEmpty();
    }

    @Test
    void listarEgresosAndObtenerPorNumeroShouldValidateAndDelegate() {
        Egreso existing = seedActiveEgreso(1L, 1002L, EXPECTED_BOGOTA_NOW);

        EgresoFiltro filtro = new EgresoFiltro(null, null, null, null, null, 0, 20, EgresoSort.NUMERO_DESC);
        EgresoPageResult page = egresoService.listarEgresos(filtro);
        assertThat(page.content()).containsExactly(existing);
        assertThat(page.totalValorActivo()).isEqualTo(new BigDecimal("25000.00"));

        assertThatThrownBy(() -> egresoService.listarEgresos(null))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("filtro");

        assertThat(egresoService.obtenerPorNumero(1002L)).isEqualTo(existing);

        assertThatThrownBy(() -> egresoService.obtenerPorNumero(0L))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("numero");

        assertThatThrownBy(() -> egresoService.obtenerPorNumero(9999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void anularEgresoShouldAnnulSuccessfullyClampClockSkewAndEmitAudit() {
        // Caso nominal: reloj actual posterior a creadoEn
        seedActiveEgreso(10L, 1002L, EXPECTED_BOGOTA_NOW.minusMinutes(10));

        Egreso annulled = egresoService.anularEgreso(new AnularEgresoCommand(
                1002L, "  Error en el beneficiario  ", 1L, "001", "127.0.0.1"));

        assertThat(annulled.estado()).isEqualTo(EstadoEgreso.ANULADO);
        assertThat(annulled.anulacion()).isNotNull();
        assertThat(annulled.anulacion().motivo()).isEqualTo("Error en el beneficiario");
        assertThat(annulled.anulacion().anuladoEn()).isEqualTo(EXPECTED_BOGOTA_NOW);
        assertThat(annulled.anulacion().anuladoEn().getOffset()).isEqualTo(BOGOTA_OFFSET);
        assertThat(auditAppender.list).hasSize(1);
        assertThat(auditAppender.list.getFirst().getFormattedMessage())
                .contains("TREASURY_EVENT=EGRESO_ANNULLED")
                .contains("numero=1002");

        // Caso clock skew: si el reloj estuviera antes de creadoEn, anuladoEn se ajusta a creadoEn
        OffsetDateTime futureCreadoEn = EXPECTED_BOGOTA_NOW.plusMinutes(5);
        seedActiveEgreso(11L, 1003L, futureCreadoEn);

        Egreso clamped = egresoService.anularEgreso(new AnularEgresoCommand(
                1003L, "Anulacion con desfase de reloj", 1L, "001", "127.0.0.1"));

        assertThat(clamped.anulacion()).isNotNull();
        assertThat(clamped.anulacion().anuladoEn()).isEqualTo(futureCreadoEn);
    }

    @Test
    void anularEgresoShouldRejectInvalidMotivoBeforeLockAndHandle404And409() {
        // 1. Validacion previa al bloqueo
        assertThatThrownBy(() -> egresoService.anularEgreso(null))
                .isInstanceOf(ValidationDomainException.class);
        assertThatThrownBy(() -> egresoService.anularEgreso(new AnularEgresoCommand(0L, "Motivo valido", 1L, "001", "127.0.0.1")))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("numero");
        assertThatThrownBy(() -> egresoService.anularEgreso(new AnularEgresoCommand(1002L, "1234", 1L, "001", "127.0.0.1")))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("motivo");
        assertThatThrownBy(() -> egresoService.anularEgreso(new AnularEgresoCommand(1002L, "Motivo\ninvalido", 1L, "001", "127.0.0.1")))
                .isInstanceOf(ValidationDomainException.class)
                .extracting("field").isEqualTo("motivo");
        assertThat(egresoRepositoryPort.lockCalls).isZero();
        assertThat(egresoRepositoryPort.markAsAnnulledCalls).isZero();

        // 2. 404 si no existe
        assertThatThrownBy(() -> egresoService.anularEgreso(new AnularEgresoCommand(
                9999L, "Motivo valido de prueba", 1L, "001", "127.0.0.1")))
                .isInstanceOf(ResourceNotFoundException.class);

        // 3. 409 si ya estaba ANULADO (sin invocar markAsAnnulled)
        Egreso alreadyAnnulled = new Egreso(
                20L, 1004L, "PROVEEDOR", new BigDecimal("10000.00"), "CONCEPTO",
                EXPECTED_BOGOTA_NOW.minusHours(1), "DIEZ MIL PESOS M/L",
                EstadoEgreso.ANULADO, SELLER, EXPECTED_BOGOTA_NOW.minusHours(1),
                new AnulacionInfo(ADMIN, EXPECTED_BOGOTA_NOW.minusMinutes(30), "Ya anulado"));
        egresoRepositoryPort.store(alreadyAnnulled);

        assertThatThrownBy(() -> egresoService.anularEgreso(new AnularEgresoCommand(
                1004L, "Segundo intento de anulacion", 1L, "001", "127.0.0.1")))
                .isInstanceOf(BusinessConflictException.class);
        assertThat(egresoRepositoryPort.markAsAnnulledCalls).isZero();

        // 4. 409 si markAsAnnulled retorna false (carrera residual)
        seedActiveEgreso(21L, 1005L, EXPECTED_BOGOTA_NOW.minusMinutes(10));
        egresoRepositoryPort.forceMarkAsAnnulledReturnFalse = true;

        assertThatThrownBy(() -> egresoService.anularEgreso(new AnularEgresoCommand(
                1005L, "Carrera concurrente", 1L, "001", "127.0.0.1")))
                .isInstanceOf(BusinessConflictException.class);
        assertThat(auditAppender.list).isEmpty();
    }

    private Egreso seedActiveEgreso(long id, long numero, OffsetDateTime creadoEn) {
        Egreso egreso = new Egreso(
                id,
                numero,
                "PROVEEDOR DEMO",
                new BigDecimal("25000.00"),
                "COMPRA INSUMOS",
                creadoEn,
                "VEINTICINCO MIL PESOS M/L",
                EstadoEgreso.ACTIVO,
                SELLER,
                creadoEn,
                null);
        egresoRepositoryPort.store(egreso);
        return egreso;
    }

    private static final class RecordingNumberToWordsService extends NumberToWordsService {

        private final List<String> callOrder;

        RecordingNumberToWordsService(MoneyFormatter moneyFormatter, List<String> callOrder) {
            super(moneyFormatter);
            this.callOrder = callOrder;
        }

        @Override
        public String convertir(BigDecimal valor) {
            callOrder.add("numberToWords");
            return super.convertir(valor);
        }
    }

    private static final class FakeConsecutiveControlPort implements ConsecutiveControlPort {

        long ultimoNumero;
        int lockAndIncrementCalls;
        private final List<String> callOrder;

        FakeConsecutiveControlPort(long initialUltimoNumero, List<String> callOrder) {
            this.ultimoNumero = initialUltimoNumero;
            this.callOrder = callOrder;
        }

        @Override
        public Optional<ConsecutivoEstado> findByTipoDocumento(TipoDocumento tipoDocumento) {
            return Optional.of(new ConsecutivoEstado(tipoDocumento, ultimoNumero, null));
        }

        @Override
        public Optional<ConsecutivoAsignado> lockAndIncrement(TipoDocumento tipoDocumento, OffsetDateTime updatedAt) {
            callOrder.add("lockAndIncrement");
            lockAndIncrementCalls++;
            ultimoNumero++;
            return Optional.of(ConsecutivoAsignado.of(tipoDocumento, ultimoNumero, null));
        }
    }

    private static final class FakeEgresoRepositoryPort implements EgresoRepositoryPort {

        private final Map<Long, Egreso> byNumero = new HashMap<>();
        private final List<String> callOrder;
        private long nextId = 100L;
        int insertCalls;
        int lockCalls;
        int markAsAnnulledCalls;
        boolean forceMarkAsAnnulledReturnFalse;

        FakeEgresoRepositoryPort(List<String> callOrder) {
            this.callOrder = callOrder;
        }

        void store(Egreso egreso) {
            byNumero.put(egreso.numero(), egreso);
        }

        @Override
        public Egreso insert(NuevoEgresoData data) {
            callOrder.add("insert");
            insertCalls++;
            Egreso created = new Egreso(
                    nextId++,
                    data.numero(),
                    data.nombre(),
                    data.valor(),
                    data.concepto(),
                    data.fecha(),
                    data.letras(),
                    EstadoEgreso.ACTIVO,
                    SELLER,
                    data.createdAt(),
                    null);
            byNumero.put(created.numero(), created);
            return created;
        }

        @Override
        public Optional<Egreso> findByNumero(long numero) {
            return Optional.ofNullable(byNumero.get(numero));
        }

        @Override
        public EgresoPageResult findPage(EgresoFiltro filtro) {
            List<Egreso> all = new ArrayList<>(byNumero.values());
            BigDecimal totalActivo = all.stream()
                    .filter(e -> e.estado() == EstadoEgreso.ACTIVO)
                    .map(Egreso::valor)
                    .reduce(new BigDecimal("0.00"), BigDecimal::add);
            int totalPages = all.isEmpty() ? 0 : 1;
            return new EgresoPageResult(all, filtro.page(), filtro.size(), all.size(), totalPages, totalActivo);
        }

        @Override
        public Optional<LockedEgresoState> lockByNumeroForUpdate(long numero) {
            lockCalls++;
            Egreso found = byNumero.get(numero);
            if (found == null) {
                return Optional.empty();
            }
            return Optional.of(new LockedEgresoState(found.id(), found.numero(), found.estado(), found.creadoEn()));
        }

        @Override
        public boolean markAsAnnulled(long id, long anuladoPor, OffsetDateTime anuladoEn, String motivoAnulacion) {
            markAsAnnulledCalls++;
            if (forceMarkAsAnnulledReturnFalse) {
                return false;
            }
            Optional<Egreso> match = byNumero.values().stream().filter(e -> e.id().equals(id)).findFirst();
            if (match.isEmpty() || match.get().estado() != EstadoEgreso.ACTIVO) {
                return false;
            }
            Egreso existing = match.get();
            Egreso updated = new Egreso(
                    existing.id(),
                    existing.numero(),
                    existing.nombre(),
                    existing.valor(),
                    existing.concepto(),
                    existing.fecha(),
                    existing.letras(),
                    EstadoEgreso.ANULADO,
                    existing.creadoPor(),
                    existing.creadoEn(),
                    new AnulacionInfo(ADMIN, anuladoEn, motivoAnulacion));
            byNumero.put(updated.numero(), updated);
            return true;
        }
    }
}
