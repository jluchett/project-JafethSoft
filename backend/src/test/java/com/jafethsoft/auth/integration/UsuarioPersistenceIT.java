package com.jafethsoft.auth.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jafethsoft.auth.domain.AuthUserAccount;
import com.jafethsoft.auth.domain.RoleCatalogPort;
import com.jafethsoft.auth.domain.RoleCode;
import com.jafethsoft.auth.domain.RoleInfo;
import com.jafethsoft.auth.domain.UserAccountPort;
import com.jafethsoft.auth.domain.UserAccountStatus;
import com.jafethsoft.shared.infrastructure.flyway.SafeTestFlywayCleanGuard;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Pruebas de integracion reales sobre PostgreSQL 16.3 ({@code jafethsoft_test}) para
 * la persistencia JPA/SQL parametrizada del modulo {@code auth} (ADR-010):
 * validacion {@code ddl-auto=validate} (incluyendo {@code SMALLINT}), {@code JOIN FETCH} con
 * {@code open-in-view=false}, proyeccion liviana y actualizaciones atomicas de bloqueo/clave.
 *
 * <p>No se anota con {@code @Transactional} para ejercitar transacciones reales en PostgreSQL.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UsuarioPersistenceIT {

    private final UserAccountPort userAccountPort;
    private final RoleCatalogPort roleCatalogPort;
    private final PasswordEncoder passwordEncoder;
    private final PlatformTransactionManager transactionManager;
    private final JdbcTemplate jdbcTemplate;
    private final Flyway flyway;
    private final SafeTestFlywayCleanGuard safeTestFlywayCleanGuard;

    @Autowired
    UsuarioPersistenceIT(
            UserAccountPort userAccountPort,
            RoleCatalogPort roleCatalogPort,
            PasswordEncoder passwordEncoder,
            PlatformTransactionManager transactionManager,
            JdbcTemplate jdbcTemplate,
            Flyway flyway,
            SafeTestFlywayCleanGuard safeTestFlywayCleanGuard) {
        this.userAccountPort = userAccountPort;
        this.roleCatalogPort = roleCatalogPort;
        this.passwordEncoder = passwordEncoder;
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
    void shouldLoadClosedRoleCatalogFromPerfiles() {
        List<RoleInfo> roles = roleCatalogPort.findAllRoles();

        assertThat(roles).hasSize(3);
        assertThat(roles).extracting(RoleInfo::codigo).containsExactly("01", "02", "03");
        assertThat(roles).extracting(RoleInfo::authority)
                .containsExactly("ROLE_ADMIN", "ROLE_ACCOUNTANT", "ROLE_SELLER");

        assertThat(roleCatalogPort.findRoleByAuthority(RoleCode.ADMIN.getAuthority()))
                .isPresent()
                .get()
                .extracting(RoleInfo::nombre)
                .isEqualTo("ADMINISTRADOR");
        assertThat(roleCatalogPort.findRoleByCodigo("02"))
                .isPresent()
                .get()
                .extracting(RoleInfo::authority)
                .isEqualTo("ROLE_ACCOUNTANT");
    }

    @Test
    void shouldInsertBootstrapAdminIdempotentlyAndLoadWithJoinFetchOutsideTransaction() {
        String hash = passwordEncoder.encode("ClaveIntegracionSegura2026!");

        Boolean firstInsert = newRequiresNewTx().execute(status -> {
            userAccountPort.acquireBootstrapAdvisoryLock();
            return userAccountPort.insertBootstrapAdminIfAbsent(
                    "001",
                    "ADMINISTRADOR INTEGRACION",
                    hash,
                    RoleCode.ADMIN.getAuthority());
        });
        assertThat(firstInsert).isTrue();

        Boolean duplicateInsert = newRequiresNewTx().execute(status ->
                userAccountPort.insertBootstrapAdminIfAbsent(
                        "001",
                        "OTRO NOMBRE",
                        hash,
                        RoleCode.ADMIN.getAuthority()));
        assertThat(duplicateInsert).isFalse();
        assertThat(userAccountPort.countUsers()).isEqualTo(1L);

        // Consultas fuera de transaccion verifican JOIN FETCH con spring.jpa.open-in-view=false
        AuthUserAccount byCodigo = userAccountPort.findByCodigo("001").orElseThrow();
        assertThat(byCodigo.codigo()).isEqualTo("001");
        assertThat(byCodigo.nombre()).isEqualTo("ADMINISTRADOR INTEGRACION");
        assertThat(byCodigo.passwordHash()).isEqualTo(hash);
        assertThat(byCodigo.rol().authority()).isEqualTo("ROLE_ADMIN");
        assertThat(byCodigo.activo()).isTrue();
        assertThat(byCodigo.mustChangePassword()).isTrue();
        assertThat(byCodigo.failedLoginAttempts()).isEqualTo((short) 0);
        assertThat(byCodigo.lockedUntil()).isNull();
        assertThat(byCodigo.lastLoginAt()).isNull();

        AuthUserAccount byId = userAccountPort.findById(byCodigo.id()).orElseThrow();
        assertThat(byId.codigo()).isEqualTo("001");
        assertThat(byId.rol().codigo()).isEqualTo("01");

        UserAccountStatus statusProjection = userAccountPort.findAccountStatusById(byCodigo.id()).orElseThrow();
        assertThat(statusProjection).isEqualTo(new UserAccountStatus(byCodigo.id(), true, true));
    }

    @Test
    void shouldAtomicallyTrackFailedLoginsLockoutResetAndSuccessfulLogin() {
        AuthUserAccount created = insertAdmin("010", "ADMIN LOCKOUT TEST");
        Long userId = created.id();
        short maxAttempts = 5;
        Instant t0 = Instant.parse("2026-12-04T14:00:00Z");
        Instant lockUntil = t0.plus(15, ChronoUnit.MINUTES);

        // Intentos 1..4 incrementan contador sin bloquear
        for (short attempt = 1; attempt <= 4; attempt++) {
            Instant attemptTime = t0.plusSeconds(attempt);
            Integer updated = newRequiresNewTx().execute(status ->
                    userAccountPort.recordFailedLoginAttempt(userId, maxAttempts, attemptTime, lockUntil));
            assertThat(updated).isEqualTo(1);

            AuthUserAccount snapshot = userAccountPort.findById(userId).orElseThrow();
            assertThat(snapshot.failedLoginAttempts()).isEqualTo(attempt);
            assertThat(snapshot.lockedUntil()).isNull();
        }

        // Intento 5 alcanza maxAttempts y fija locked_until
        Integer fifthUpdate = newRequiresNewTx().execute(status ->
                userAccountPort.recordFailedLoginAttempt(userId, maxAttempts, t0.plusSeconds(5), lockUntil));
        assertThat(fifthUpdate).isEqualTo(1);

        AuthUserAccount lockedAccount = userAccountPort.findById(userId).orElseThrow();
        assertThat(lockedAccount.failedLoginAttempts()).isEqualTo((short) 5);
        assertThat(lockedAccount.lockedUntil()).isEqualTo(lockUntil);
        assertThat(lockedAccount.isLockedAt(t0.plus(5, ChronoUnit.MINUTES))).isTrue();

        // Mientras esta bloqueado, ni fallo ni exito modifican la fila
        Instant whileLocked = t0.plus(5, ChronoUnit.MINUTES);
        Integer ignoredFail = newRequiresNewTx().execute(status ->
                userAccountPort.recordFailedLoginAttempt(
                        userId, maxAttempts, whileLocked, whileLocked.plus(15, ChronoUnit.MINUTES)));
        assertThat(ignoredFail).isZero();

        Integer blockedSuccess = newRequiresNewTx().execute(status ->
                userAccountPort.recordSuccessfulLogin(userId, whileLocked));
        assertThat(blockedSuccess).isZero();

        // Expirado el bloqueo, un nuevo fallo reinicia contador a 1 y limpia locked_until
        Instant afterExpiry = lockUntil.plusSeconds(1);
        Integer postExpiryFail = newRequiresNewTx().execute(status ->
                userAccountPort.recordFailedLoginAttempt(
                        userId, maxAttempts, afterExpiry, afterExpiry.plus(15, ChronoUnit.MINUTES)));
        assertThat(postExpiryFail).isEqualTo(1);

        AuthUserAccount afterResetFail = userAccountPort.findById(userId).orElseThrow();
        assertThat(afterResetFail.failedLoginAttempts()).isEqualTo((short) 1);
        assertThat(afterResetFail.lockedUntil()).isNull();

        // Login exitoso reinicia failed_login_attempts=0, locked_until=NULL y registra last_login_at
        Instant loginTime = afterExpiry.plusSeconds(10);
        Integer loginUpdated = newRequiresNewTx().execute(status ->
                userAccountPort.recordSuccessfulLogin(userId, loginTime));
        assertThat(loginUpdated).isEqualTo(1);

        AuthUserAccount loggedIn = userAccountPort.findById(userId).orElseThrow();
        assertThat(loggedIn.failedLoginAttempts()).isEqualTo((short) 0);
        assertThat(loggedIn.lockedUntil()).isNull();
        assertThat(loggedIn.lastLoginAt()).isEqualTo(loginTime);
    }

    @Test
    void shouldRejectSuccessfulLoginWhenAccountIsInactiveAndUpdatePasswordClearingMustChange() {
        AuthUserAccount created = insertAdmin("020", "ADMIN PASSWORD TEST");
        Long userId = created.id();

        String newHash = passwordEncoder.encode("NuevaClaveSeguraCambiada2026!");
        Instant changeTime = Instant.parse("2026-12-04T15:30:00Z");

        Integer passwordUpdated = newRequiresNewTx().execute(status ->
                userAccountPort.updatePasswordAndClearMustChange(userId, newHash, changeTime, userId));
        assertThat(passwordUpdated).isEqualTo(1);

        AuthUserAccount afterChange = userAccountPort.findById(userId).orElseThrow();
        assertThat(afterChange.passwordHash()).isEqualTo(newHash);
        assertThat(afterChange.mustChangePassword()).isFalse();

        UserAccountStatus statusAfterChange = userAccountPort.findAccountStatusById(userId).orElseThrow();
        assertThat(statusAfterChange).isEqualTo(new UserAccountStatus(userId, true, false));

        Long updatedByInDb = jdbcTemplate.queryForObject(
                "SELECT updated_by FROM usuarios WHERE id = ?",
                Long.class,
                userId);
        assertThat(updatedByInDb).isEqualTo(userId);

        // Cuenta desactivada no debe permitir recordSuccessfulLogin ni updatePasswordAndClearMustChange (SEC-E3-04)
        jdbcTemplate.update("UPDATE usuarios SET activo = FALSE, must_change_password = TRUE WHERE id = ?", userId);
        Integer inactiveLogin = newRequiresNewTx().execute(status ->
                userAccountPort.recordSuccessfulLogin(userId, changeTime.plusSeconds(30)));
        assertThat(inactiveLogin).isZero();

        String rejectedHash = passwordEncoder.encode("OtraClaveRechazada2026!");
        Integer inactivePasswordUpdate = newRequiresNewTx().execute(status ->
                userAccountPort.updatePasswordAndClearMustChange(userId, rejectedHash, changeTime.plusSeconds(45), userId));
        assertThat(inactivePasswordUpdate).isZero();

        AuthUserAccount unchangedInactive = userAccountPort.findById(userId).orElseThrow();
        assertThat(unchangedInactive.passwordHash()).isEqualTo(newHash);
        assertThat(unchangedInactive.mustChangePassword()).isTrue();
    }

    @Test
    void shouldRejectNonPositiveMaxAttemptsInRecordFailedLoginAttempt() {
        AuthUserAccount created = insertAdmin("030", "ADMIN GUARD TEST");
        Instant now = Instant.parse("2026-12-04T16:00:00Z");

        assertThatThrownBy(() -> userAccountPort.recordFailedLoginAttempt(
                created.id(),
                (short) 0,
                now,
                now.plus(15, ChronoUnit.MINUTES)))
                .isInstanceOf(InvalidDataAccessApiUsageException.class)
                .hasCauseInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maxAttempts");
    }

    private AuthUserAccount insertAdmin(String codigo, String nombre) {
        String hash = passwordEncoder.encode("ClaveTemporalAdmin2026!");
        Boolean inserted = newRequiresNewTx().execute(status ->
                userAccountPort.insertBootstrapAdminIfAbsent(
                        codigo,
                        nombre,
                        hash,
                        RoleCode.ADMIN.getAuthority()));
        assertThat(inserted).isTrue();
        return userAccountPort.findByCodigo(codigo).orElseThrow();
    }

    private TransactionTemplate newRequiresNewTx() {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return template;
    }
}
