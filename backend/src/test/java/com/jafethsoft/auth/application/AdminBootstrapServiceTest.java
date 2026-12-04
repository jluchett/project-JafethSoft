package com.jafethsoft.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.jafethsoft.auth.config.AuthProperties;
import com.jafethsoft.auth.config.PasswordEncoderConfig;
import com.jafethsoft.auth.domain.RoleCatalogPort;
import com.jafethsoft.auth.domain.RoleCode;
import com.jafethsoft.auth.domain.RoleInfo;
import com.jafethsoft.auth.domain.UserAccountPort;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Pruebas unitarias de {@link AdminBootstrapService} (ADR-010, SEC-E1-01):
 * bloqueo advisory, idempotencia sin exigir secretos cuando ya hay usuarios,
 * validaciones fail-fast, rechazo de placeholders change_me y cero fugas de secretos en logs.
 */
class AdminBootstrapServiceTest {

    private static final RoleInfo ADMIN_ROLE = new RoleInfo(1L, "01", "ADMINISTRADOR", "ROLE_ADMIN");

    private UserAccountPort userAccountPort;
    private RoleCatalogPort roleCatalogPort;
    private PasswordEncoder passwordEncoder;
    private Logger serviceLogger;
    private ListAppender<ILoggingEvent> logAppender;

    @BeforeEach
    void setUp() {
        userAccountPort = mock(UserAccountPort.class);
        roleCatalogPort = mock(RoleCatalogPort.class);
        passwordEncoder = new PasswordEncoderConfig().passwordEncoder();

        serviceLogger = (Logger) LoggerFactory.getLogger(AdminBootstrapService.class);
        logAppender = new ListAppender<>();
        logAppender.start();
        serviceLogger.addAppender(logAppender);
    }

    @AfterEach
    void tearDown() {
        serviceLogger.detachAppender(logAppender);
    }

    @Test
    void shouldSkipBootstrapWithoutRequiringEnvVarsWhenUsersAlreadyExist() {
        when(userAccountPort.countUsers()).thenReturn(1L);

        AdminBootstrapService service = new AdminBootstrapService(
                userAccountPort,
                roleCatalogPort,
                passwordEncoder,
                propertiesWithBootstrap(null, null, null));

        boolean created = service.bootstrapIfEmpty();

        assertThat(created).isFalse();
        InOrder order = inOrder(userAccountPort);
        order.verify(userAccountPort).acquireBootstrapAdvisoryLock();
        order.verify(userAccountPort).countUsers();
        verify(userAccountPort, never()).insertBootstrapAdminIfAbsent(anyString(), anyString(), anyString(), anyString());

        assertThat(logAppender.list)
                .hasSize(1)
                .first()
                .satisfies(event -> {
                    assertThat(event.getLevel()).isEqualTo(Level.INFO);
                    assertThat(event.getFormattedMessage())
                            .isEqualTo("Bootstrap inicial omitido: ya existen usuarios registrados.");
                });
    }

    @Test
    void shouldCreateInitialAdminWithArgon2HashAndZeroSecretLeaksInLogs() {
        String rawPassword = "BootstrapAdmin#Secret2026!";
        when(userAccountPort.countUsers()).thenReturn(0L);
        when(roleCatalogPort.findRoleByAuthority(RoleCode.ADMIN.getAuthority())).thenReturn(Optional.of(ADMIN_ROLE));
        when(userAccountPort.insertBootstrapAdminIfAbsent(
                eq("001"),
                eq("ADMINISTRADOR PRINCIPAL"),
                anyString(),
                eq("ROLE_ADMIN")))
                .thenReturn(true);

        AdminBootstrapService service = new AdminBootstrapService(
                userAccountPort,
                roleCatalogPort,
                passwordEncoder,
                propertiesWithBootstrap("  001  ", "  ADMINISTRADOR PRINCIPAL  ", rawPassword));

        boolean created = service.bootstrapIfEmpty();

        assertThat(created).isTrue();

        ArgumentCaptor<String> hashCaptor = ArgumentCaptor.forClass(String.class);
        InOrder order = inOrder(userAccountPort, roleCatalogPort);
        order.verify(userAccountPort).acquireBootstrapAdvisoryLock();
        order.verify(userAccountPort).countUsers();
        order.verify(roleCatalogPort).findRoleByAuthority("ROLE_ADMIN");
        order.verify(userAccountPort).insertBootstrapAdminIfAbsent(
                eq("001"),
                eq("ADMINISTRADOR PRINCIPAL"),
                hashCaptor.capture(),
                eq("ROLE_ADMIN"));

        String storedHash = hashCaptor.getValue();
        assertThat(storedHash).startsWith("{argon2}$argon2id$");
        assertThat(passwordEncoder.matches(rawPassword, storedHash)).isTrue();

        assertThat(logAppender.list)
                .hasSize(1)
                .first()
                .satisfies(event -> {
                    assertThat(event.getLevel()).isEqualTo(Level.INFO);
                    assertThat(event.getFormattedMessage())
                            .contains("001")
                            .doesNotContain(rawPassword)
                            .doesNotContain(storedHash)
                            .doesNotContain("{argon2}");
                });
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "123456789012345678901"})
    void shouldFailFastWhenAdminCodeIsInvalid(String invalidCode) {
        String rawPassword = "ValidSecretPassword2026!";
        when(userAccountPort.countUsers()).thenReturn(0L);

        AdminBootstrapService service = new AdminBootstrapService(
                userAccountPort,
                roleCatalogPort,
                passwordEncoder,
                propertiesWithBootstrap(invalidCode, "ADMINISTRADOR", rawPassword));

        assertThatThrownBy(service::bootstrapIfEmpty)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_BOOTSTRAP_ADMIN_CODE")
                .hasMessageNotContaining(rawPassword);

        verify(userAccountPort, never()).insertBootstrapAdminIfAbsent(anyString(), anyString(), anyString(), anyString());
        assertNoSecretInLogs(rawPassword);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void shouldFailFastWhenAdminNameIsNullOrBlank(String invalidName) {
        String rawPassword = "ValidSecretPassword2026!";
        when(userAccountPort.countUsers()).thenReturn(0L);

        AdminBootstrapService service = new AdminBootstrapService(
                userAccountPort,
                roleCatalogPort,
                passwordEncoder,
                propertiesWithBootstrap("001", invalidName, rawPassword));

        assertThatThrownBy(service::bootstrapIfEmpty)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_BOOTSTRAP_ADMIN_NAME")
                .hasMessageNotContaining(rawPassword);

        verify(userAccountPort, never()).insertBootstrapAdminIfAbsent(anyString(), anyString(), anyString(), anyString());
        assertNoSecretInLogs(rawPassword);
    }

    @Test
    void shouldFailFastWhenAdminNameExceeds100Chars() {
        String rawPassword = "ValidSecretPassword2026!";
        when(userAccountPort.countUsers()).thenReturn(0L);

        AdminBootstrapService service = new AdminBootstrapService(
                userAccountPort,
                roleCatalogPort,
                passwordEncoder,
                propertiesWithBootstrap("001", "A".repeat(101), rawPassword));

        assertThatThrownBy(service::bootstrapIfEmpty)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_BOOTSTRAP_ADMIN_NAME")
                .hasMessageNotContaining(rawPassword);

        assertNoSecretInLogs(rawPassword);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"            ", "Corta12345!"})
    void shouldFailFastWhenAdminPasswordIsMissingBlankOrTooShortWithoutLeakingSecret(String invalidPassword) {
        when(userAccountPort.countUsers()).thenReturn(0L);

        AdminBootstrapService service = new AdminBootstrapService(
                userAccountPort,
                roleCatalogPort,
                passwordEncoder,
                propertiesWithBootstrap("001", "ADMINISTRADOR", invalidPassword));

        assertThatThrownBy(service::bootstrapIfEmpty)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_BOOTSTRAP_ADMIN_PASSWORD")
                .satisfies(ex -> {
                    if (invalidPassword != null && !invalidPassword.isBlank()) {
                        assertThat(ex.getMessage()).doesNotContain(invalidPassword);
                    }
                });

        verify(userAccountPort, never()).insertBootstrapAdminIfAbsent(anyString(), anyString(), anyString(), anyString());
        if (invalidPassword != null && !invalidPassword.isBlank()) {
            assertNoSecretInLogs(invalidPassword);
        }
    }

    @Test
    void shouldFailFastWhenAdminPasswordExceeds128CharsWithoutLeakingSecret() {
        String overlongPassword = "P".repeat(129);
        when(userAccountPort.countUsers()).thenReturn(0L);

        AdminBootstrapService service = new AdminBootstrapService(
                userAccountPort,
                roleCatalogPort,
                passwordEncoder,
                propertiesWithBootstrap("001", "ADMINISTRADOR", overlongPassword));

        assertThatThrownBy(service::bootstrapIfEmpty)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_BOOTSTRAP_ADMIN_PASSWORD")
                .hasMessageNotContaining(overlongPassword);

        assertNoSecretInLogs(overlongPassword);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "change_me_2026_secure",
            "CHANGE_ME_ADMIN_2026",
            "changeme12345678",
            "Admin-ChangeMe-2026!",
            "super-change-me-pass",
            "Mi_ChAnGe-Me_Clave99"
    })
    void shouldRejectInsecurePlaceholderPasswordsCaseInsensitivelyWithoutLeakingValue(String placeholderPassword) {
        when(userAccountPort.countUsers()).thenReturn(0L);

        AdminBootstrapService service = new AdminBootstrapService(
                userAccountPort,
                roleCatalogPort,
                passwordEncoder,
                propertiesWithBootstrap("001", "ADMINISTRADOR", placeholderPassword));

        assertThatThrownBy(service::bootstrapIfEmpty)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("marcador inseguro")
                .hasMessageNotContaining(placeholderPassword);

        verify(userAccountPort, never()).insertBootstrapAdminIfAbsent(anyString(), anyString(), anyString(), anyString());
        assertNoSecretInLogs(placeholderPassword);
    }

    @Test
    void shouldFailFastWhenAdminRoleIsMissingInCatalog() {
        String rawPassword = "ValidSecretPassword2026!";
        when(userAccountPort.countUsers()).thenReturn(0L);
        when(roleCatalogPort.findRoleByAuthority("ROLE_ADMIN")).thenReturn(Optional.empty());

        AdminBootstrapService service = new AdminBootstrapService(
                userAccountPort,
                roleCatalogPort,
                passwordEncoder,
                propertiesWithBootstrap("001", "ADMINISTRADOR", rawPassword));

        assertThatThrownBy(service::bootstrapIfEmpty)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ROLE_ADMIN")
                .hasMessageNotContaining(rawPassword);

        assertNoSecretInLogs(rawPassword);
    }

    @ParameterizedTest
    @ValueSource(strings = {"001\r\nFAKE", "001\nBAD", "001\u0000NULL", "001\tTAB"})
    void shouldRejectControlCharactersInAdminCode(String codeWithControl) {
        String rawPassword = "BootstrapAdmin#Secret2026!";
        when(userAccountPort.countUsers()).thenReturn(0L);

        AdminBootstrapService service = new AdminBootstrapService(
                userAccountPort,
                roleCatalogPort,
                passwordEncoder,
                propertiesWithBootstrap(codeWithControl, "ADMINISTRADOR", rawPassword));

        assertThatThrownBy(service::bootstrapIfEmpty)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("caracteres de control")
                .hasMessageNotContaining(rawPassword);

        verify(userAccountPort, never()).insertBootstrapAdminIfAbsent(anyString(), anyString(), anyString(), anyString());
        assertNoSecretInLogs(rawPassword);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN\r\nINJECTED", "ADMIN\nLINE", "ADMIN\u0000ZERO"})
    void shouldRejectControlCharactersInAdminName(String nameWithControl) {
        String rawPassword = "BootstrapAdmin#Secret2026!";
        when(userAccountPort.countUsers()).thenReturn(0L);

        AdminBootstrapService service = new AdminBootstrapService(
                userAccountPort,
                roleCatalogPort,
                passwordEncoder,
                propertiesWithBootstrap("001", nameWithControl, rawPassword));

        assertThatThrownBy(service::bootstrapIfEmpty)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("caracteres de control")
                .hasMessageNotContaining(rawPassword);

        verify(userAccountPort, never()).insertBootstrapAdminIfAbsent(anyString(), anyString(), anyString(), anyString());
        assertNoSecretInLogs(rawPassword);
    }

    private AuthProperties propertiesWithBootstrap(String code, String name, String password) {
        return new AuthProperties(
                new AuthProperties.Bootstrap(true, code, name, password),
                new AuthProperties.Cookie(false, "Lax"),
                new AuthProperties.Cors(List.of("http://localhost:5173")),
                new AuthProperties.Session(8),
                new AuthProperties.BruteForce(5, 15),
                new AuthProperties.RateLimit(20, 15, 10_000));
    }

    private void assertNoSecretInLogs(String secret) {
        assertThat(logAppender.list)
                .allSatisfy(event -> {
                    assertThat(event.getFormattedMessage()).doesNotContain(secret);
                    assertThat(event.getFormattedMessage()).doesNotContain("{argon2}");
                });
    }
}
