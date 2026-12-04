package com.jafethsoft.auth.infrastructure.persistence;

import com.jafethsoft.auth.domain.UserAccountStatus;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repositorio Spring Data JPA sobre {@code usuarios} con {@code JOIN FETCH} para
 * {@code open-in-view: false} y actualizaciones atomicas 100 % parametrizadas (ADR-010).
 */
public interface JpaUsuarioRepository extends JpaRepository<UsuarioEntity, Long> {

    @Query("""
            SELECT u
            FROM UsuarioEntity u
            JOIN FETCH u.perfil
            WHERE u.codigo = :codigo
            """)
    Optional<UsuarioEntity> findByCodigoWithPerfil(@Param("codigo") String codigo);

    @Query("""
            SELECT u
            FROM UsuarioEntity u
            JOIN FETCH u.perfil
            WHERE u.id = :id
            """)
    Optional<UsuarioEntity> findByIdWithPerfil(@Param("id") Long id);

    @Query("""
            SELECT new com.jafethsoft.auth.domain.UserAccountStatus(u.id, u.activo, u.mustChangePassword)
            FROM UsuarioEntity u
            WHERE u.id = :userId
            """)
    Optional<UserAccountStatus> findAccountStatusById(@Param("userId") Long userId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE usuarios
            SET failed_login_attempts = CAST(
                    LEAST(
                        (CASE WHEN locked_until IS NOT NULL AND locked_until <= CAST(:now AS TIMESTAMPTZ) THEN 0 ELSE failed_login_attempts END) + 1,
                        :maxAttempts
                    ) AS SMALLINT
                ),
                locked_until = CASE
                    WHEN (CASE WHEN locked_until IS NOT NULL AND locked_until <= CAST(:now AS TIMESTAMPTZ) THEN 0 ELSE failed_login_attempts END) + 1 >= :maxAttempts
                    THEN CAST(:lockUntil AS TIMESTAMPTZ)
                    ELSE CAST(NULL AS TIMESTAMPTZ)
                END
            WHERE id = :userId
              AND (locked_until IS NULL OR locked_until <= CAST(:now AS TIMESTAMPTZ))
            """, nativeQuery = true)
    int recordFailedLoginAttempt(
            @Param("userId") Long userId,
            @Param("maxAttempts") short maxAttempts,
            @Param("now") Instant now,
            @Param("lockUntil") Instant lockUntil);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE usuarios
            SET failed_login_attempts = 0,
                locked_until = CAST(NULL AS TIMESTAMPTZ),
                last_login_at = CAST(:now AS TIMESTAMPTZ)
            WHERE id = :userId
              AND activo = TRUE
              AND (locked_until IS NULL OR locked_until <= CAST(:now AS TIMESTAMPTZ))
            """, nativeQuery = true)
    int recordSuccessfulLogin(
            @Param("userId") Long userId,
            @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE usuarios
            SET password_hash = :passwordHash,
                must_change_password = FALSE,
                updated_at = CAST(:now AS TIMESTAMPTZ),
                updated_by = CAST(:updatedBy AS BIGINT)
            WHERE id = :userId
              AND activo = TRUE
            """, nativeQuery = true)
    int updatePasswordAndClearMustChange(
            @Param("userId") Long userId,
            @Param("passwordHash") String passwordHash,
            @Param("now") Instant now,
            @Param("updatedBy") Long updatedBy);
}
