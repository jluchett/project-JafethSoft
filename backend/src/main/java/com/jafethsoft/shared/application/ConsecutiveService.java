package com.jafethsoft.shared.application;

import com.jafethsoft.shared.domain.ConsecutiveControlPort;
import com.jafethsoft.shared.domain.ConsecutivoAsignado;
import com.jafethsoft.shared.domain.ConsecutivoEstado;
import com.jafethsoft.shared.domain.ConsecutivoProvisional;
import com.jafethsoft.shared.domain.TipoDocumento;
import com.jafethsoft.shared.domain.exception.ResourceNotFoundException;
import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Servicio transversal para la consulta provisional (sin bloqueo ni reserva) y la asignacion
 * atomica definitiva de consecutivos dentro de la transaccion del caso de uso llamador
 * (ADR-007, CMP-04).
 */
@Service
public class ConsecutiveService {

    private final ConsecutiveControlPort consecutiveControlPort;
    private final Clock clock;

    public ConsecutiveService(ConsecutiveControlPort consecutiveControlPort, Clock clock) {
        this.consecutiveControlPort = Objects.requireNonNull(
                consecutiveControlPort, "consecutiveControlPort no puede ser nulo");
        this.clock = Objects.requireNonNull(clock, "clock no puede ser nulo");
    }

    /**
     * Consulta {@code ultimo_numero + 1} sin bloquear ni reservar la fila en {@code control_consecutivos}.
     */
    @Transactional(readOnly = true)
    public ConsecutivoProvisional consultarSiguienteProvisional(TipoDocumento tipoDocumento) {
        validarTipoDocumento(tipoDocumento);
        ConsecutivoEstado estado = consecutiveControlPort.findByTipoDocumento(tipoDocumento)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe configuración de consecutivo para el tipo de documento "
                                + tipoDocumento + "."));

        long numeroProvisional = Math.addExact(estado.ultimoNumero(), 1L);
        return ConsecutivoProvisional.of(tipoDocumento, numeroProvisional, estado.prefijo());
    }

    /**
     * Adquiere bloqueo pesimista {@code SELECT ... FOR UPDATE} e incrementa el consecutivo
     * dentro de la transaccion activa del caso de uso llamador ({@link Propagation#MANDATORY}).
     * Si la transaccion llamadora revierte, PostgreSQL libera el bloqueo y deshace el incremento
     * sin dejar huecos fantasma.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public ConsecutivoAsignado obtenerSiguienteDefinitivo(TipoDocumento tipoDocumento) {
        validarTipoDocumento(tipoDocumento);
        OffsetDateTime ahora = OffsetDateTime.now(clock);
        return consecutiveControlPort.lockAndIncrement(tipoDocumento, ahora)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe configuración de consecutivo para el tipo de documento "
                                + tipoDocumento + "."));
    }

    private void validarTipoDocumento(TipoDocumento tipoDocumento) {
        if (tipoDocumento == null) {
            throw new ValidationDomainException(
                    "tipoDocumento", "El tipo de documento es obligatorio.");
        }
    }
}
