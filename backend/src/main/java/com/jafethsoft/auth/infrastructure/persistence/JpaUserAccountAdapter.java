package com.jafethsoft.auth.infrastructure.persistence;

import com.jafethsoft.auth.domain.AuthUserAccount;
import com.jafethsoft.auth.domain.RoleCatalogPort;
import com.jafethsoft.auth.domain.RoleInfo;
import com.jafethsoft.auth.domain.UserAccountPort;
import com.jafethsoft.auth.domain.UserAccountStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Adaptador de persistencia JPA + {@link JdbcClient} parametrizado que implementa los puertos
 * {@link UserAccountPort} y {@link RoleCatalogPort} sobre PostgreSQL 16 (ADR-010).
 */
@Repository
public class JpaUserAccountAdapter implements UserAccountPort, RoleCatalogPort {

    static final long BOOTSTRAP_ADVISORY_LOCK_KEY = 7461666574680001L;

    private static final String ACQUIRE_BOOTSTRAP_LOCK_SQL =
            "SELECT pg_advisory_xact_lock(:lockKey)";

    private static final String INSERT_BOOTSTRAP_ADMIN_SQL = """
            INSERT INTO usuarios (
                codigo,
                nombre,
                password_hash,
                perfil_id,
                activo,
                must_change_password,
                failed_login_attempts,
                locked_until,
                last_login_at,
                created_at,
                created_by,
                updated_at,
                updated_by
            )
            SELECT
                :codigo,
                :nombre,
                :passwordHash,
                p.id,
                TRUE,
                TRUE,
                0,
                NULL,
                NULL,
                :now,
                NULL,
                :now,
                NULL
            FROM perfiles p
            WHERE p.authority = :authority
            ON CONFLICT (codigo) DO NOTHING
            """;

    private final JpaUsuarioRepository usuarioRepository;
    private final JpaPerfilRepository perfilRepository;
    private final JdbcClient jdbcClient;
    private final Clock businessClock;

    public JpaUserAccountAdapter(
            JpaUsuarioRepository usuarioRepository,
            JpaPerfilRepository perfilRepository,
            JdbcClient jdbcClient,
            Clock businessClock) {
        this.usuarioRepository = Objects.requireNonNull(usuarioRepository, "usuarioRepository no puede ser nulo");
        this.perfilRepository = Objects.requireNonNull(perfilRepository, "perfilRepository no puede ser nulo");
        this.jdbcClient = Objects.requireNonNull(jdbcClient, "jdbcClient no puede ser nulo");
        this.businessClock = Objects.requireNonNull(businessClock, "businessClock no puede ser nulo");
    }

    @Override
    public Optional<AuthUserAccount> findByCodigo(String codigo) {
        Objects.requireNonNull(codigo, "codigo no puede ser nulo");
        return usuarioRepository.findByCodigoWithPerfil(codigo).map(this::toDomain);
    }

    @Override
    public Optional<AuthUserAccount> findById(Long userId) {
        Objects.requireNonNull(userId, "userId no puede ser nulo");
        return usuarioRepository.findByIdWithPerfil(userId).map(this::toDomain);
    }

    @Override
    public Optional<UserAccountStatus> findAccountStatusById(Long userId) {
        Objects.requireNonNull(userId, "userId no puede ser nulo");
        return usuarioRepository.findAccountStatusById(userId);
    }

    @Override
    public long countUsers() {
        return usuarioRepository.count();
    }

    @Override
    public void acquireBootstrapAdvisoryLock() {
        jdbcClient.sql(ACQUIRE_BOOTSTRAP_LOCK_SQL)
                .param("lockKey", BOOTSTRAP_ADVISORY_LOCK_KEY)
                .query((rs, rowNum) -> Boolean.TRUE)
                .single();
    }

    @Override
    public boolean insertBootstrapAdminIfAbsent(
            String codigo,
            String nombre,
            String passwordHash,
            String roleAuthority) {
        Objects.requireNonNull(codigo, "codigo no puede ser nulo");
        Objects.requireNonNull(nombre, "nombre no puede ser nulo");
        Objects.requireNonNull(passwordHash, "passwordHash no puede ser nulo");
        Objects.requireNonNull(roleAuthority, "roleAuthority no puede ser nulo");

        OffsetDateTime now = OffsetDateTime.now(businessClock);

        int insertedRows = jdbcClient.sql(INSERT_BOOTSTRAP_ADMIN_SQL)
                .param("codigo", codigo)
                .param("nombre", nombre)
                .param("passwordHash", passwordHash)
                .param("authority", roleAuthority)
                .param("now", now)
                .update();

        return insertedRows > 0;
    }

    @Override
    public int recordFailedLoginAttempt(Long userId, short maxAttempts, Instant now, Instant lockUntil) {
        Objects.requireNonNull(userId, "userId no puede ser nulo");
        Objects.requireNonNull(now, "now no puede ser nulo");
        Objects.requireNonNull(lockUntil, "lockUntil no puede ser nulo");
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts debe ser >= 1");
        }
        return usuarioRepository.recordFailedLoginAttempt(userId, maxAttempts, now, lockUntil);
    }

    @Override
    public int recordSuccessfulLogin(Long userId, Instant now) {
        Objects.requireNonNull(userId, "userId no puede ser nulo");
        Objects.requireNonNull(now, "now no puede ser nulo");
        return usuarioRepository.recordSuccessfulLogin(userId, now);
    }

    @Override
    public int updatePasswordAndClearMustChange(Long userId, String passwordHash, Instant now, Long updatedBy) {
        Objects.requireNonNull(userId, "userId no puede ser nulo");
        Objects.requireNonNull(passwordHash, "passwordHash no puede ser nulo");
        Objects.requireNonNull(now, "now no puede ser nulo");
        return usuarioRepository.updatePasswordAndClearMustChange(userId, passwordHash, now, updatedBy);
    }

    @Override
    public Optional<RoleInfo> findRoleByAuthority(String authority) {
        Objects.requireNonNull(authority, "authority no puede ser nulo");
        return perfilRepository.findByAuthority(authority).map(this::toDomain);
    }

    @Override
    public Optional<RoleInfo> findRoleByCodigo(String codigo) {
        Objects.requireNonNull(codigo, "codigo no puede ser nulo");
        return perfilRepository.findByCodigo(codigo).map(this::toDomain);
    }

    @Override
    public List<RoleInfo> findAllRoles() {
        return perfilRepository.findAllByOrderByCodigoAsc().stream()
                .map(this::toDomain)
                .toList();
    }

    private RoleInfo toDomain(PerfilEntity entity) {
        return new RoleInfo(
                entity.getId(),
                entity.getCodigo(),
                entity.getNombre(),
                entity.getAuthority());
    }

    private AuthUserAccount toDomain(UsuarioEntity entity) {
        return new AuthUserAccount(
                entity.getId(),
                entity.getCodigo(),
                entity.getNombre(),
                entity.getPasswordHash(),
                toDomain(entity.getPerfil()),
                entity.isActivo(),
                entity.isMustChangePassword(),
                entity.getFailedLoginAttempts(),
                entity.getLockedUntil(),
                entity.getLastLoginAt());
    }
}
