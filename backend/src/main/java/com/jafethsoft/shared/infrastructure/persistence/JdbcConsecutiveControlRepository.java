package com.jafethsoft.shared.infrastructure.persistence;

import com.jafethsoft.shared.domain.ConsecutiveControlPort;
import com.jafethsoft.shared.domain.ConsecutivoAsignado;
import com.jafethsoft.shared.domain.ConsecutivoEstado;
import com.jafethsoft.shared.domain.TipoDocumento;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Adaptador JDBC parametrizado sobre {@code control_consecutivos} en PostgreSQL 16
 * con bloqueo pesimista {@code SELECT ... FOR UPDATE} y proteccion {@code SET LOCAL lock_timeout = '5s'}
 * (ADR-007, postgresql-target-model.md §3.1).
 */
@Repository
public class JdbcConsecutiveControlRepository implements ConsecutiveControlPort {

    private static final String SET_LOCAL_LOCK_TIMEOUT_SQL = "SET LOCAL lock_timeout = '5s'";

    private static final String SELECT_BY_TIPO_SQL = """
            SELECT ultimo_numero, prefijo
            FROM control_consecutivos
            WHERE tipo_documento = :tipoDocumento
            """;

    private static final String SELECT_FOR_UPDATE_SQL = """
            SELECT ultimo_numero, prefijo
            FROM control_consecutivos
            WHERE tipo_documento = :tipoDocumento
            FOR UPDATE
            """;

    private static final String UPDATE_CONSECUTIVO_SQL = """
            UPDATE control_consecutivos
            SET ultimo_numero = :nuevoNumero,
                updated_at = :updatedAt
            WHERE tipo_documento = :tipoDocumento
            """;

    private final JdbcClient jdbcClient;

    public JdbcConsecutiveControlRepository(JdbcClient jdbcClient) {
        this.jdbcClient = Objects.requireNonNull(jdbcClient, "jdbcClient no puede ser nulo");
    }

    @Override
    public Optional<ConsecutivoEstado> findByTipoDocumento(TipoDocumento tipoDocumento) {
        Objects.requireNonNull(tipoDocumento, "tipoDocumento no puede ser nulo");
        return jdbcClient.sql(SELECT_BY_TIPO_SQL)
                .param("tipoDocumento", tipoDocumento.name())
                .query((rs, rowNum) -> new ConsecutivoEstado(
                        tipoDocumento,
                        rs.getLong("ultimo_numero"),
                        rs.getString("prefijo")))
                .optional();
    }

    @Override
    public Optional<ConsecutivoAsignado> lockAndIncrement(
            TipoDocumento tipoDocumento,
            OffsetDateTime updatedAt) {

        Objects.requireNonNull(tipoDocumento, "tipoDocumento no puede ser nulo");
        Objects.requireNonNull(updatedAt, "updatedAt no puede ser nulo");

        jdbcClient.sql(SET_LOCAL_LOCK_TIMEOUT_SQL).update();

        Optional<ConsecutivoEstado> estadoActual = jdbcClient.sql(SELECT_FOR_UPDATE_SQL)
                .param("tipoDocumento", tipoDocumento.name())
                .query((rs, rowNum) -> new ConsecutivoEstado(
                        tipoDocumento,
                        rs.getLong("ultimo_numero"),
                        rs.getString("prefijo")))
                .optional();

        if (estadoActual.isEmpty()) {
            return Optional.empty();
        }

        ConsecutivoEstado estado = estadoActual.get();
        long nuevoNumero = Math.addExact(estado.ultimoNumero(), 1L);

        jdbcClient.sql(UPDATE_CONSECUTIVO_SQL)
                .param("nuevoNumero", nuevoNumero)
                .param("updatedAt", updatedAt)
                .param("tipoDocumento", tipoDocumento.name())
                .update();

        return Optional.of(ConsecutivoAsignado.of(tipoDocumento, nuevoNumero, estado.prefijo()));
    }
}
