package com.jafethsoft.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jafethsoft.auth.config.AuthProperties;
import com.jafethsoft.auth.config.PasswordEncoderConfig;
import com.jafethsoft.auth.domain.AuthUserAccount;
import com.jafethsoft.auth.domain.RoleInfo;
import com.jafethsoft.auth.domain.UserAccountPort;
import com.jafethsoft.auth.domain.exception.InvalidCredentialsException;
import com.jafethsoft.shared.config.TimeConfig;
import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pruebas unitarias de {@link AuthService} (ADR-010, DEC-IMPL-14):
 * autenticacion exitosa, mitigacion timing attack con DUMMY_PASSWORD_HASH,
 * anti-enumeracion 401 uniforme, bloqueo temporal, TOCTOU y politica de cambio de clave.
 */
class AuthServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-04T15:00:00Z");
    private static final RoleInfo ADMIN_ROLE = new RoleInfo(1L, "01", "ADMINISTRADOR", "ROLE_ADMIN");
    private static final String VALID_PASSWORD = "ClaveAdminSegura#2026!";

    private UserAccountPort userAccountPort;
    private PasswordEncoder passwordEncoder;
    private LoginAttemptTracker loginAttemptTracker;
    private SecurityAuditLogger securityAuditLogger;
    private AuthService authService;
    private String validHash;

    @BeforeEach
    void setUp() {
        userAccountPort = mock(UserAccountPort.class);
        passwordEncoder = new PasswordEncoderConfig().passwordEncoder();
        validHash = passwordEncoder.encode(VALID_PASSWORD);
        loginAttemptTracker = mock(LoginAttemptTracker.class);
        securityAuditLogger = mock(SecurityAuditLogger.class);
        Clock fixedClock = Clock.fixed(FIXED_NOW, TimeConfig.BOGOTA_ZONE);
        AuthProperties properties = new AuthProperties(
                new AuthProperties.Bootstrap(false, null, null, null),
                new AuthProperties.Cookie(false, "Lax"),
                new AuthProperties.Cors(List.of()),
                new AuthProperties.Session(8),
                new AuthProperties.BruteForce(5, 15),
                new AuthProperties.RateLimit(20, 15, 10_000));

        authService = new AuthService(
                userAccountPort,
                passwordEncoder,
                loginAttemptTracker,
                securityAuditLogger,
                properties,
                fixedClock);
    }

    @Test
    void shouldAuthenticateValidUserAndRecordSuccess() {
        AuthUserAccount account = activeAccount((short) 0, null, true);
        when(userAccountPort.findByCodigo("001")).thenReturn(Optional.of(account));
        when(loginAttemptTracker.recordSuccess(1L, FIXED_NOW)).thenReturn(1);

        JafethUserPrincipal principal = authService.authenticate("  001  ", VALID_PASSWORD, "127.0.0.1");

        assertThat(principal.getId()).isEqualTo(1L);
        assertThat(principal.getCodigo()).isEqualTo("001");
        assertThat(principal.getRol().authority()).isEqualTo("ROLE_ADMIN");
        assertThat(principal.isMustChangePassword()).isTrue();
        assertThat(principal.getPassword()).isEmpty();
        assertThat(principal.toString()).doesNotContain(validHash);

        verify(loginAttemptTracker).recordSuccess(1L, FIXED_NOW);
        verify(securityAuditLogger).logLoginSuccess(1L, "001", "ROLE_ADMIN", "127.0.0.1");
    }

    @Test
    void shouldReturnUniformInvalidCredentialsAndExecuteDummyHashWhenAccountUnknownInactiveOrLocked() {
        PasswordEncoder mockEncoder = mock(PasswordEncoder.class);
        when(mockEncoder.encode(anyString())).thenReturn("{argon2}$argon2id$dummy");
        when(mockEncoder.matches(anyString(), anyString())).thenReturn(false);

        AuthService serviceWithMockEncoder = new AuthService(
                userAccountPort,
                mockEncoder,
                loginAttemptTracker,
                securityAuditLogger,
                new AuthProperties(null, null, null, null, null, null),
                Clock.fixed(FIXED_NOW, TimeConfig.BOGOTA_ZONE));

        // 1) Desconocido
        when(userAccountPort.findByCodigo("999")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> serviceWithMockEncoder.authenticate("999", "CualquierClave12!", "10.0.0.1"))
                .isInstanceOf(InvalidCredentialsException.class)
                .satisfies(ex -> assertThat(((InvalidCredentialsException) ex).getErrorType())
                        .isEqualTo("authentication-failed"));

        // 2) Inactivo
        AuthUserAccount inactive = new AuthUserAccount(
                2L, "002", "INACTIVO", validHash, ADMIN_ROLE, false, false, (short) 0, null, null);
        when(userAccountPort.findByCodigo("002")).thenReturn(Optional.of(inactive));
        assertThatThrownBy(() -> serviceWithMockEncoder.authenticate("002", VALID_PASSWORD, "10.0.0.2"))
                .isInstanceOf(InvalidCredentialsException.class);

        // 3) Bloqueado
        AuthUserAccount locked = activeAccount((short) 5, FIXED_NOW.plus(Duration.ofMinutes(10)), false);
        when(userAccountPort.findByCodigo("001")).thenReturn(Optional.of(locked));
        assertThatThrownBy(() -> serviceWithMockEncoder.authenticate("001", VALID_PASSWORD, "10.0.0.3"))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(mockEncoder).matches("CualquierClave12!", "{argon2}$argon2id$dummy");
        verify(mockEncoder, times(2)).matches(VALID_PASSWORD, "{argon2}$argon2id$dummy");
        verify(loginAttemptTracker, never()).recordFailure(anyLong(), any(), anyInt(), any());
        verify(loginAttemptTracker, never()).recordSuccess(anyLong(), any());
    }

    @Test
    void shouldTrackFailedAttemptAndLogAccountLockedWhenThresholdReached() {
        AuthUserAccount beforeLock = activeAccount((short) 4, null, false);
        AuthUserAccount afterLock = activeAccount((short) 5, FIXED_NOW.plus(Duration.ofMinutes(15)), false);
        when(userAccountPort.findByCodigo("001")).thenReturn(Optional.of(beforeLock));
        when(loginAttemptTracker.recordFailure(
                eq(1L), eq(FIXED_NOW), eq(5), eq(FIXED_NOW.plus(Duration.ofMinutes(15)))))
                .thenReturn(1);
        when(userAccountPort.findById(1L)).thenReturn(Optional.of(afterLock));

        assertThatThrownBy(() -> authService.authenticate("001", "ClaveErronea#2026", "127.0.0.1"))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(securityAuditLogger).logAccountLocked(1L, "001", 5, "127.0.0.1");
    }

    @Test
    void shouldFailAuthenticationOnToctouWhenRecordSuccessUpdatesZeroRows() {
        AuthUserAccount account = activeAccount((short) 0, null, false);
        when(userAccountPort.findByCodigo("001")).thenReturn(Optional.of(account));
        when(loginAttemptTracker.recordSuccess(1L, FIXED_NOW)).thenReturn(0);

        assertThatThrownBy(() -> authService.authenticate("001", VALID_PASSWORD, "127.0.0.1"))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(securityAuditLogger).logLoginFailed("001", "state_changed_concurrently", "127.0.0.1");
    }

    @Test
    void shouldReturnActiveCurrentUserAndRejectInactiveOrMissing() {
        AuthUserAccount account = activeAccount((short) 0, null, false);
        when(userAccountPort.findById(1L)).thenReturn(Optional.of(account));
        assertThat(authService.getCurrentUser(1L)).isEqualTo(account);

        AuthUserAccount inactive = new AuthUserAccount(
                2L, "002", "INACTIVO", validHash, ADMIN_ROLE, false, false, (short) 0, null, null);
        when(userAccountPort.findById(2L)).thenReturn(Optional.of(inactive));
        assertThatThrownBy(() -> authService.getCurrentUser(2L))
                .isInstanceOf(InvalidCredentialsException.class);

        when(userAccountPort.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> authService.getCurrentUser(99L))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void shouldChangePasswordWithArgon2HashOutsideWriteTransactionAndClearMustChangePassword() throws Exception {
        Method changePasswordMethod = AuthService.class.getMethod(
                "changePassword", Long.class, String.class, String.class, String.class);
        assertThat(changePasswordMethod.isAnnotationPresent(Transactional.class))
                .as("AuthService.changePassword no debe retener transaccion JDBC durante Argon2id (QA-E3-08)")
                .isFalse();

        AuthUserAccount account = activeAccount((short) 0, null, true);
        when(userAccountPort.findById(1L)).thenReturn(Optional.of(account));
        when(loginAttemptTracker.updatePasswordAndClearMustChange(eq(1L), anyString(), eq(FIXED_NOW), eq(1L)))
                .thenReturn(1);

        String newPassword = "NuevaClaveSuperSegura#2026!";
        JafethUserPrincipal updated = authService.changePassword(1L, VALID_PASSWORD, newPassword, "127.0.0.1");

        assertThat(updated.isMustChangePassword()).isFalse();
        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        verify(loginAttemptTracker).updatePasswordAndClearMustChange(
                eq(1L), hashCaptor.capture(), eq(FIXED_NOW), eq(1L));
        assertThat(hashCaptor.getValue()).startsWith("{argon2}$argon2id$");
        assertThat(passwordEncoder.matches(newPassword, hashCaptor.getValue())).isTrue();
        verify(securityAuditLogger).logPasswordChanged(1L, "001", "127.0.0.1");
    }

    @Test
    void shouldSerializeAndDeserializeJafethUserPrincipalWithRoleInfoCleanly() throws Exception {
        JafethUserPrincipal original = new JafethUserPrincipal(
                1L, "001", "ADMINISTRADOR PRINCIPAL", ADMIN_ROLE, true, false);

        byte[] serialized;
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
                ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(original);
            serialized = baos.toByteArray();
        }

        JafethUserPrincipal deserialized;
        try (ByteArrayInputStream bais = new ByteArrayInputStream(serialized);
                ObjectInputStream ois = new ObjectInputStream(bais)) {
            deserialized = (JafethUserPrincipal) ois.readObject();
        }

        assertThat(deserialized.getId()).isEqualTo(1L);
        assertThat(deserialized.getCodigo()).isEqualTo("001");
        assertThat(deserialized.getNombre()).isEqualTo("ADMINISTRADOR PRINCIPAL");
        assertThat(deserialized.getRol()).isEqualTo(ADMIN_ROLE);
        assertThat(deserialized.isActivo()).isTrue();
        assertThat(deserialized.isMustChangePassword()).isFalse();
        assertThat(deserialized.getPassword()).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"            ", "Corta12345!"})
    void shouldRejectInvalidNewPasswordPolicyWith400ValidationDomainException(String invalidNewPassword) {
        assertThatThrownBy(() -> authService.changePassword(1L, VALID_PASSWORD, invalidNewPassword, "127.0.0.1"))
                .isInstanceOf(ValidationDomainException.class);
        verify(loginAttemptTracker, never()).updatePasswordAndClearMustChange(anyLong(), anyString(), any(), any());
    }

    @Test
    void shouldRejectNewPasswordEqualToCurrentOrOver128Chars() {
        assertThatThrownBy(() -> authService.changePassword(1L, VALID_PASSWORD, VALID_PASSWORD, "127.0.0.1"))
                .isInstanceOf(ValidationDomainException.class)
                .hasMessageContaining("distinta");

        assertThatThrownBy(() -> authService.changePassword(1L, VALID_PASSWORD, "A".repeat(129), "127.0.0.1"))
                .isInstanceOf(ValidationDomainException.class)
                .hasMessageContaining("128");
    }

    @Test
    void shouldRejectChangePasswordWhenCurrentPasswordWrongOrAccountDeactivatedConcurrently() {
        AuthUserAccount account = activeAccount((short) 0, null, true);
        when(userAccountPort.findById(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> authService.changePassword(
                1L, "ClaveActualIncorrecta2026!", "NuevaClaveValida#2026!", "127.0.0.1"))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(securityAuditLogger).logPasswordChangeFailed(1L, "001", "invalid_current_password", "127.0.0.1");

        when(loginAttemptTracker.updatePasswordAndClearMustChange(eq(1L), anyString(), eq(FIXED_NOW), eq(1L)))
                .thenReturn(0);
        assertThatThrownBy(() -> authService.changePassword(
                1L, VALID_PASSWORD, "NuevaClaveValida#2026!", "127.0.0.1"))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(securityAuditLogger).logPasswordChangeFailed(1L, "001", "account_inactive", "127.0.0.1");
        verify(securityAuditLogger, never()).logPasswordChanged(anyLong(), anyString(), anyString());
    }

    private AuthUserAccount activeAccount(short failedAttempts, Instant lockedUntil, boolean mustChange) {
        return new AuthUserAccount(
                1L,
                "001",
                "ADMINISTRADOR PRINCIPAL",
                validHash,
                ADMIN_ROLE,
                true,
                mustChange,
                failedAttempts,
                lockedUntil,
                null);
    }
}
