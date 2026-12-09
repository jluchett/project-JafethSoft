package com.jafethsoft.treasury.application;

import com.jafethsoft.shared.application.ConsecutiveService;
import com.jafethsoft.shared.application.NumberToWordsService;
import com.jafethsoft.shared.config.TimeConfig;
import com.jafethsoft.shared.domain.ConsecutivoAsignado;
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
import com.jafethsoft.treasury.domain.EstadoEgreso;
import com.jafethsoft.treasury.domain.LockedEgresoState;
import com.jafethsoft.treasury.domain.NuevoEgresoData;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Servicio de aplicacion del modulo {@code treasury} (Caja Menor / Egresos inmutables).
 * Orquesta validaciones previas al bloqueo, asignacion atomica de consecutivos (ADR-007),
 * conversion monetaria a letras (ADR-008), consulta paginada consistente y anulacion auditada
 * exclusiva de Administrador (ADR-003, DEC-IMPL-17).
 */
@Service
public class EgresoService {

    private final EgresoRepositoryPort egresoRepositoryPort;
    private final ConsecutiveService consecutiveService;
    private final NumberToWordsService numberToWordsService;
    private final TreasuryAuditLogger treasuryAuditLogger;
    private final Clock clock;

    public EgresoService(
            EgresoRepositoryPort egresoRepositoryPort,
            ConsecutiveService consecutiveService,
            NumberToWordsService numberToWordsService,
            TreasuryAuditLogger treasuryAuditLogger,
            Clock clock) {
        this.egresoRepositoryPort = Objects.requireNonNull(
                egresoRepositoryPort, "egresoRepositoryPort no puede ser nulo");
        this.consecutiveService = Objects.requireNonNull(
                consecutiveService, "consecutiveService no puede ser nulo");
        this.numberToWordsService = Objects.requireNonNull(
                numberToWordsService, "numberToWordsService no puede ser nulo");
        this.treasuryAuditLogger = Objects.requireNonNull(
                treasuryAuditLogger, "treasuryAuditLogger no puede ser nulo");
        this.clock = Objects.requireNonNull(clock, "clock no puede ser nulo");
    }

    @Transactional(readOnly = true)
    public ConsecutivoProvisional consultarSiguienteNumeroProvisional() {
        return consecutiveService.consultarSiguienteProvisional(TipoDocumento.CAJA_MENOR);
    }

    @Transactional
    public EgresoCreadoResult crearEgreso(CrearEgresoCommand command) {
        if (command == null) {
            throw new ValidationDomainException("command", "Los datos del egreso son obligatorios.");
        }
        if (command.usuarioId() <= 0L) {
            throw new ValidationDomainException(
                    "usuarioId", "El identificador del usuario autenticado debe ser mayor que cero.");
        }
        if (command.numeroProvisionalMostrado() != null && command.numeroProvisionalMostrado() <= 0L) {
            throw new ValidationDomainException(
                    "numeroProvisionalMostrado", "El número provisional mostrado debe ser mayor que cero.");
        }

        // Validaciones y calculo de letras ANTES de adquirir bloqueo en control_consecutivos
        String nombreNormalizado = validateAndNormalizeText("nombre", command.nombre());
        String conceptoNormalizado = validateAndNormalizeText("concepto", command.concepto());
        BigDecimal valorNormalizado = validateAndNormalizeValor(command.valor());
        String letras = numberToWordsService.convertir(valorNormalizado);

        OffsetDateTime ahora = currentBogotaTimestamp();
        ConsecutivoAsignado asignado = consecutiveService.obtenerSiguienteDefinitivo(TipoDocumento.CAJA_MENOR);

        NuevoEgresoData data = new NuevoEgresoData(
                asignado.numero(),
                nombreNormalizado,
                valorNormalizado,
                conceptoNormalizado,
                ahora,
                letras,
                command.usuarioId(),
                ahora);

        Egreso creado = egresoRepositoryPort.insert(data);
        boolean numeroCambio = command.numeroProvisionalMostrado() != null
                && !command.numeroProvisionalMostrado().equals(creado.numero());

        treasuryAuditLogger.logEgresoCreated(
                creado.numero(),
                creado.valor(),
                command.usuarioId(),
                command.usuarioCodigo(),
                numeroCambio,
                command.clientIp());

        return new EgresoCreadoResult(creado, numeroCambio);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public EgresoPageResult listarEgresos(EgresoFiltro filtro) {
        if (filtro == null) {
            throw new ValidationDomainException("filtro", "El filtro de consulta es obligatorio.");
        }
        return egresoRepositoryPort.findPage(filtro);
    }

    @Transactional(readOnly = true)
    public Egreso obtenerPorNumero(long numero) {
        if (numero <= 0L) {
            throw new ValidationDomainException("numero", "El número de egreso debe ser mayor que cero.");
        }
        return egresoRepositoryPort.findByNumero(numero)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un egreso registrado con el número " + numero + "."));
    }

    @Transactional
    public Egreso anularEgreso(AnularEgresoCommand command) {
        if (command == null) {
            throw new ValidationDomainException("command", "Los datos de anulación son obligatorios.");
        }
        if (command.numero() <= 0L) {
            throw new ValidationDomainException("numero", "El número de egreso debe ser mayor que cero.");
        }
        if (command.usuarioId() <= 0L) {
            throw new ValidationDomainException(
                    "usuarioId", "El identificador del usuario autenticado debe ser mayor que cero.");
        }

        // Validacion del motivo ANTES de adquirir bloqueo FOR UPDATE
        String motivoNormalizado = AnulacionInfo.validateAndNormalizeMotivo("motivo", command.motivo());

        LockedEgresoState locked = egresoRepositoryPort.lockByNumeroForUpdate(command.numero())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un egreso registrado con el número " + command.numero() + "."));

        if (locked.estado() == EstadoEgreso.ANULADO) {
            throw new BusinessConflictException(
                    "El egreso #" + command.numero() + " ya se encuentra en estado ANULADO.");
        }

        OffsetDateTime ahora = currentBogotaTimestamp();
        OffsetDateTime anuladoEn = ahora.isBefore(locked.creadoEn()) ? locked.creadoEn() : ahora;

        boolean updated = egresoRepositoryPort.markAsAnnulled(
                locked.id(), command.usuarioId(), anuladoEn, motivoNormalizado);
        if (!updated) {
            throw new BusinessConflictException(
                    "El egreso #" + command.numero() + " ya se encuentra en estado ANULADO.");
        }

        Egreso anulado = egresoRepositoryPort.findByNumero(command.numero())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un egreso registrado con el número " + command.numero() + "."));

        treasuryAuditLogger.logEgresoAnnulled(
                anulado.numero(),
                command.usuarioId(),
                command.usuarioCodigo(),
                command.clientIp());

        return anulado;
    }

    private OffsetDateTime currentBogotaTimestamp() {
        return OffsetDateTime.now(clock)
                .atZoneSameInstant(TimeConfig.BOGOTA_ZONE)
                .toOffsetDateTime()
                .truncatedTo(ChronoUnit.MICROS);
    }

    private static BigDecimal validateAndNormalizeValor(BigDecimal rawValor) {
        if (rawValor == null) {
            throw new ValidationDomainException("valor", "El valor del egreso es obligatorio.");
        }
        if (rawValor.scale() > 2) {
            throw new ValidationDomainException("valor", "El valor del egreso admite máximo 2 decimales.");
        }
        if (rawValor.compareTo(NuevoEgresoData.MIN_VALOR) < 0) {
            throw new ValidationDomainException(
                    "valor", "El valor mínimo permitido para un egreso de Caja Menor es $1.000 COP.");
        }
        if (rawValor.compareTo(NuevoEgresoData.MAX_VALOR) > 0) {
            throw new ValidationDomainException(
                    "valor", "El valor del egreso no puede superar 999999999999.00 COP.");
        }
        return rawValor.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static String validateAndNormalizeText(String field, String raw) {
        if (raw == null) {
            throw new ValidationDomainException(field, "El campo " + field + " es obligatorio.");
        }
        if (raw.codePoints().anyMatch(Character::isISOControl)) {
            throw new ValidationDomainException(
                    field, "El campo " + field + " no puede contener caracteres de control.");
        }
        String stripped = raw.strip();
        if (stripped.isEmpty()) {
            throw new ValidationDomainException(field, "El campo " + field + " no puede estar vacío.");
        }
        if (stripped.length() > NuevoEgresoData.MAX_TEXT_LENGTH) {
            throw new ValidationDomainException(
                    field,
                    "El campo " + field + " no puede superar " + NuevoEgresoData.MAX_TEXT_LENGTH + " caracteres.");
        }
        return stripped;
    }
}
