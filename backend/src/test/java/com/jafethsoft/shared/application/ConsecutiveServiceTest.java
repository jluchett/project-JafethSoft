package com.jafethsoft.shared.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.jafethsoft.shared.config.TimeConfig;
import com.jafethsoft.shared.domain.ConsecutiveControlPort;
import com.jafethsoft.shared.domain.ConsecutivoAsignado;
import com.jafethsoft.shared.domain.ConsecutivoEstado;
import com.jafethsoft.shared.domain.ConsecutivoProvisional;
import com.jafethsoft.shared.domain.TipoDocumento;
import com.jafethsoft.shared.domain.exception.ResourceNotFoundException;
import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pruebas unitarias de ConsecutiveService (TC-CON-01, ADR-007, CMP-04):
 * flujo provisional sin bloqueo, asignacion definitiva con Propagation.MANDATORY,
 * formateo de prefijos, validaciones de dominio y reloj America/Bogota.
 */
@ExtendWith(MockitoExtension.class)
class ConsecutiveServiceTest {

    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-02T16:30:00Z");

    @Mock
    private ConsecutiveControlPort consecutiveControlPort;

    private Clock fixedBogotaClock;
    private ConsecutiveService consecutiveService;

    @BeforeEach
    void setUp() {
        fixedBogotaClock = Clock.fixed(FIXED_INSTANT, TimeConfig.BOGOTA_ZONE);
        consecutiveService = new ConsecutiveService(consecutiveControlPort, fixedBogotaClock);
    }

    @Test
    void tipoDocumentoShouldMatchExactFourV1Values() {
        assertThat(TipoDocumento.values()).containsExactly(
                TipoDocumento.CAJA_MENOR,
                TipoDocumento.FACTURA,
                TipoDocumento.CLIENTE,
                TipoDocumento.INGRESO);
    }

    @Test
    void consultarSiguienteProvisionalShouldReturnNextWithoutPrefixForCajaMenorAndNeverLock() {
        when(consecutiveControlPort.findByTipoDocumento(TipoDocumento.CAJA_MENOR))
                .thenReturn(Optional.of(new ConsecutivoEstado(TipoDocumento.CAJA_MENOR, 0L, null)));

        ConsecutivoProvisional provisional =
                consecutiveService.consultarSiguienteProvisional(TipoDocumento.CAJA_MENOR);

        assertThat(provisional.tipoDocumento()).isEqualTo(TipoDocumento.CAJA_MENOR);
        assertThat(provisional.numeroProvisional()).isEqualTo(1L);
        assertThat(provisional.prefijo()).isNull();
        assertThat(provisional.numeroFormateado()).isEqualTo("1");

        verify(consecutiveControlPort).findByTipoDocumento(TipoDocumento.CAJA_MENOR);
        verify(consecutiveControlPort, never()).lockAndIncrement(any(), any());
    }

    @Test
    void consultarSiguienteProvisionalShouldFormatPrefixForIngreso() {
        when(consecutiveControlPort.findByTipoDocumento(TipoDocumento.INGRESO))
                .thenReturn(Optional.of(new ConsecutivoEstado(TipoDocumento.INGRESO, 0L, "EDA")));

        ConsecutivoProvisional provisional =
                consecutiveService.consultarSiguienteProvisional(TipoDocumento.INGRESO);

        assertThat(provisional.tipoDocumento()).isEqualTo(TipoDocumento.INGRESO);
        assertThat(provisional.numeroProvisional()).isEqualTo(1L);
        assertThat(provisional.prefijo()).isEqualTo("EDA");
        assertThat(provisional.numeroFormateado()).isEqualTo("EDA1");

        verify(consecutiveControlPort, never()).lockAndIncrement(any(), any());
    }

    @Test
    void consultarSiguienteProvisionalShouldRejectNullTipoDocumento() {
        assertThatThrownBy(() -> consecutiveService.consultarSiguienteProvisional(null))
                .isInstanceOf(ValidationDomainException.class)
                .extracting(ex -> ((ValidationDomainException) ex).getField())
                .isEqualTo("tipoDocumento");

        verifyNoInteractions(consecutiveControlPort);
    }

    @Test
    void consultarSiguienteProvisionalShouldThrowResourceNotFoundWhenRowDoesNotExist() {
        when(consecutiveControlPort.findByTipoDocumento(TipoDocumento.FACTURA))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> consecutiveService.consultarSiguienteProvisional(TipoDocumento.FACTURA))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("FACTURA");
    }

    @Test
    void obtenerSiguienteDefinitivoShouldInvokeLockAndIncrementWithBogotaTimestamp() {
        OffsetDateTime expectedNow = OffsetDateTime.ofInstant(FIXED_INSTANT, TimeConfig.BOGOTA_ZONE);
        ConsecutivoAsignado expectedAssigned =
                ConsecutivoAsignado.of(TipoDocumento.INGRESO, 1L, "EDA");

        when(consecutiveControlPort.lockAndIncrement(TipoDocumento.INGRESO, expectedNow))
                .thenReturn(Optional.of(expectedAssigned));

        ConsecutivoAsignado result =
                consecutiveService.obtenerSiguienteDefinitivo(TipoDocumento.INGRESO);

        assertThat(result).isEqualTo(expectedAssigned);
        assertThat(result.numero()).isEqualTo(1L);
        assertThat(result.numeroFormateado()).isEqualTo("EDA1");

        ArgumentCaptor<OffsetDateTime> timestampCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(consecutiveControlPort).lockAndIncrement(
                org.mockito.ArgumentMatchers.eq(TipoDocumento.INGRESO),
                timestampCaptor.capture());

        OffsetDateTime captured = timestampCaptor.getValue();
        assertThat(captured).isEqualTo(expectedNow);
        assertThat(captured.getOffset()).isEqualTo(ZoneOffset.ofHours(-5));
    }

    @Test
    void obtenerSiguienteDefinitivoShouldRejectNullTipoDocumento() {
        assertThatThrownBy(() -> consecutiveService.obtenerSiguienteDefinitivo(null))
                .isInstanceOf(ValidationDomainException.class)
                .extracting(ex -> ((ValidationDomainException) ex).getField())
                .isEqualTo("tipoDocumento");

        verifyNoInteractions(consecutiveControlPort);
    }

    @Test
    void obtenerSiguienteDefinitivoShouldThrowResourceNotFoundWhenRowDoesNotExist() {
        when(consecutiveControlPort.lockAndIncrement(any(), any()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> consecutiveService.obtenerSiguienteDefinitivo(TipoDocumento.CLIENTE))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("CLIENTE");
    }

    @Test
    void transactionalAnnotationsMustEnforceReadOnlyForProvisionalAndMandatoryForDefinitive()
            throws NoSuchMethodException {

        Method provisionalMethod = ConsecutiveService.class.getMethod(
                "consultarSiguienteProvisional", TipoDocumento.class);
        Transactional provisionalTx = provisionalMethod.getAnnotation(Transactional.class);
        assertThat(provisionalTx)
                .as("consultarSiguienteProvisional debe declarar @Transactional(readOnly = true)")
                .isNotNull();
        assertThat(provisionalTx.readOnly()).isTrue();

        Method definitiveMethod = ConsecutiveService.class.getMethod(
                "obtenerSiguienteDefinitivo", TipoDocumento.class);
        Transactional definitiveTx = definitiveMethod.getAnnotation(Transactional.class);
        assertThat(definitiveTx)
                .as("obtenerSiguienteDefinitivo debe declarar @Transactional(propagation = Propagation.MANDATORY)")
                .isNotNull();
        assertThat(definitiveTx.propagation()).isEqualTo(Propagation.MANDATORY);
    }
}
