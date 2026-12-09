package com.jafethsoft.treasury.infrastructure.persistence;

import com.jafethsoft.shared.config.TimeConfig;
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
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptador JDBC 100 % parametrizado sobre {@code caja_menor} en PostgreSQL 16 (ADR-003, ADR-007,
 * ADR-008, DEC-IMPL-17).
 */
@Repository
public class JdbcEgresoRepositoryAdapter implements EgresoRepositoryPort {

    private static final String SET_LOCAL_LOCK_TIMEOUT_SQL = "SET LOCAL lock_timeout = '5s'";

    private static final String BASE_SELECT_EGRESO_SQL = """
            SELECT
                cm.id,
                cm.numero,
                cm.nombre,
                cm.valor,
                cm.concepto,
                cm.fecha,
                cm.letras,
                cm.estado,
                cm.created_at,
                uc.id AS created_by_id,
                uc.codigo AS created_by_codigo,
                uc.nombre AS created_by_nombre,
                cm.anulado_en,
                cm.motivo_anulacion,
                ua.id AS anulado_por_id,
                ua.codigo AS anulado_por_codigo,
                ua.nombre AS anulado_por_nombre
            FROM caja_menor cm
            INNER JOIN usuarios uc ON uc.id = cm.created_by
            LEFT JOIN usuarios ua ON ua.id = cm.anulado_por
            """;

    private static final String FIND_BY_NUMERO_SQL = BASE_SELECT_EGRESO_SQL + "WHERE cm.numero = :numero";

    private static final String INSERT_EGRESO_SQL = """
            INSERT INTO caja_menor (
                numero,
                nombre,
                valor,
                concepto,
                fecha,
                letras,
                estado,
                created_by,
                created_at
            )
            VALUES (
                :numero,
                :nombre,
                :valor,
                :concepto,
                :fecha,
                :letras,
                'ACTIVO',
                :createdBy,
                :createdAt
            )
            RETURNING id
            """;

    private static final String AGGREGATE_PREFIX_SQL = """
            SELECT
                COUNT(*) AS total_elements,
                COALESCE(SUM(cm.valor) FILTER (WHERE cm.estado = 'ACTIVO'), 0.00) AS total_valor_activo
            FROM caja_menor cm
            """;

    private static final String LOCK_BY_NUMERO_FOR_UPDATE_SQL = """
            SELECT id, numero, estado, created_at
            FROM caja_menor
            WHERE numero = :numero
            FOR UPDATE
            """;

    private static final String MARK_AS_ANNULLED_SQL = """
            UPDATE caja_menor
            SET estado = 'ANULADO',
                anulado_por = :anuladoPor,
                anulado_en = :anuladoEn,
                motivo_anulacion = :motivoAnulacion
            WHERE id = :id
              AND estado = 'ACTIVO'
            """;

    private static final EnumMap<EgresoSort, String> SORT_CLAUSES = buildSortClauses();

    private final JdbcClient jdbcClient;

    public JdbcEgresoRepositoryAdapter(JdbcClient jdbcClient) {
        this.jdbcClient = Objects.requireNonNull(jdbcClient, "jdbcClient no puede ser nulo");
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Egreso insert(NuevoEgresoData data) {
        Objects.requireNonNull(data, "data no puede ser nulo");

        OffsetDateTime fechaBogota = toBogotaMicros(data.fecha());
        OffsetDateTime createdAtBogota = toBogotaMicros(data.createdAt());

        Long insertedId = jdbcClient.sql(INSERT_EGRESO_SQL)
                .param("numero", data.numero())
                .param("nombre", data.nombre())
                .param("valor", data.valor())
                .param("concepto", data.concepto())
                .param("fecha", fechaBogota)
                .param("letras", data.letras())
                .param("createdBy", data.createdBy())
                .param("createdAt", createdAtBogota)
                .query(Long.class)
                .single();

        if (insertedId == null || insertedId <= 0L) {
            throw new IllegalStateException(
                    "PostgreSQL no devolvio un identificador valido al insertar el egreso #" + data.numero());
        }

        return queryByNumero(data.numero()).orElseThrow(() -> new IllegalStateException(
                "No fue posible recuperar el egreso recien insertado #" + data.numero()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Egreso> findByNumero(long numero) {
        if (numero <= 0L) {
            return Optional.empty();
        }
        return queryByNumero(numero);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public EgresoPageResult findPage(EgresoFiltro filtro) {
        Objects.requireNonNull(filtro, "filtro no puede ser nulo");

        List<String> predicates = new ArrayList<>();
        Map<String, Object> params = new LinkedHashMap<>();

        if (filtro.numero() != null) {
            predicates.add("cm.numero = :numero");
            params.put("numero", filtro.numero());
        }
        if (filtro.nombre() != null) {
            predicates.add("cm.nombre ILIKE :nombrePattern ESCAPE '\\'");
            params.put("nombrePattern", "%" + escapeLikePattern(filtro.nombre()) + "%");
        }
        if (filtro.estado() != null) {
            predicates.add(switch (filtro.estado()) {
                case ACTIVO -> "cm.estado = 'ACTIVO'";
                case ANULADO -> "cm.estado = 'ANULADO'";
            });
        }
        if (filtro.fechaDesde() != null) {
            predicates.add("cm.fecha >= :fechaDesde");
            params.put("fechaDesde", filtro.fechaDesde().atStartOfDay(TimeConfig.BOGOTA_ZONE).toOffsetDateTime());
        }
        if (filtro.fechaHasta() != null) {
            predicates.add("cm.fecha < :fechaHastaExclusivo");
            params.put(
                    "fechaHastaExclusivo",
                    filtro.fechaHasta().plusDays(1).atStartOfDay(TimeConfig.BOGOTA_ZONE).toOffsetDateTime());
        }

        String whereClause = predicates.isEmpty() ? "" : "WHERE " + String.join(" AND ", predicates) + "\n";
        String orderByClause = Objects.requireNonNull(
                SORT_CLAUSES.get(filtro.sort()),
                "Ordenamiento no soportado: " + filtro.sort());

        String pageSql = BASE_SELECT_EGRESO_SQL
                + whereClause
                + "ORDER BY " + orderByClause + "\n"
                + "LIMIT :limit OFFSET :offset";

        long offset = (long) filtro.page() * filtro.size();
        JdbcClient.StatementSpec pageSpec = bindParams(jdbcClient.sql(pageSql), params)
                .param("limit", filtro.size())
                .param("offset", offset);

        List<Egreso> content = pageSpec.query(JdbcEgresoRepositoryAdapter::mapEgreso).list();

        String aggregateSql = AGGREGATE_PREFIX_SQL + whereClause;
        AggregateRow aggregates = bindParams(jdbcClient.sql(aggregateSql), params)
                .query((rs, rowNum) -> new AggregateRow(
                        rs.getLong("total_elements"),
                        rs.getBigDecimal("total_valor_activo").setScale(2, RoundingMode.UNNECESSARY)))
                .single();

        int totalPages = computeTotalPages(aggregates.totalElements(), filtro.size());

        return new EgresoPageResult(
                content,
                filtro.page(),
                filtro.size(),
                aggregates.totalElements(),
                totalPages,
                aggregates.totalValorActivo());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<LockedEgresoState> lockByNumeroForUpdate(long numero) {
        if (numero <= 0L) {
            return Optional.empty();
        }

        jdbcClient.sql(SET_LOCAL_LOCK_TIMEOUT_SQL).update();

        return jdbcClient.sql(LOCK_BY_NUMERO_FOR_UPDATE_SQL)
                .param("numero", numero)
                .query((rs, rowNum) -> new LockedEgresoState(
                        rs.getLong("id"),
                        rs.getLong("numero"),
                        EstadoEgreso.fromCode(rs.getString("estado")),
                        readBogotaOffsetDateTime(rs, "created_at")))
                .optional();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean markAsAnnulled(long id, long anuladoPor, OffsetDateTime anuladoEn, String motivoAnulacion) {
        if (id <= 0L) {
            throw new ValidationDomainException("id", "El identificador del egreso debe ser mayor que cero.");
        }
        if (anuladoPor <= 0L) {
            throw new ValidationDomainException(
                    "anuladoPor",
                    "El identificador del usuario que anula debe ser mayor que cero.");
        }
        if (anuladoEn == null) {
            throw new ValidationDomainException("anuladoEn", "La fecha y hora de anulacion es obligatoria.");
        }
        String motivoNormalizado = AnulacionInfo.validateAndNormalizeMotivo("motivoAnulacion", motivoAnulacion);

        int updatedRows = jdbcClient.sql(MARK_AS_ANNULLED_SQL)
                .param("anuladoPor", anuladoPor)
                .param("anuladoEn", toBogotaMicros(anuladoEn))
                .param("motivoAnulacion", motivoNormalizado)
                .param("id", id)
                .update();

        return updatedRows == 1;
    }

    static int computeTotalPages(long totalElements, int size) {
        if (totalElements < 0L) {
            throw new IllegalArgumentException("totalElements no puede ser negativo");
        }
        if (size < 1) {
            throw new IllegalArgumentException("size debe ser mayor o igual a 1");
        }
        if (totalElements == 0L) {
            return 0;
        }
        long totalPagesLong = ((totalElements - 1L) / size) + 1L;
        return totalPagesLong > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) totalPagesLong;
    }

    static String escapeLikePattern(String raw) {
        Objects.requireNonNull(raw, "raw no puede ser nulo");
        return raw
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    private Optional<Egreso> queryByNumero(long numero) {
        return jdbcClient.sql(FIND_BY_NUMERO_SQL)
                .param("numero", numero)
                .query(JdbcEgresoRepositoryAdapter::mapEgreso)
                .optional();
    }

    private static JdbcClient.StatementSpec bindParams(
            JdbcClient.StatementSpec spec,
            Map<String, Object> params) {
        JdbcClient.StatementSpec bound = spec;
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            bound = bound.param(entry.getKey(), entry.getValue());
        }
        return bound;
    }

    private static Egreso mapEgreso(ResultSet rs, int rowNum) throws SQLException {
        Long id = rs.getLong("id");
        Long numero = rs.getLong("numero");
        String nombre = rs.getString("nombre");
        BigDecimal valor = rs.getBigDecimal("valor").setScale(2, RoundingMode.UNNECESSARY);
        String concepto = rs.getString("concepto");
        OffsetDateTime fecha = readBogotaOffsetDateTime(rs, "fecha");
        String letras = rs.getString("letras");
        EstadoEgreso estado = EstadoEgreso.fromCode(rs.getString("estado"));
        OffsetDateTime creadoEn = readBogotaOffsetDateTime(rs, "created_at");

        UsuarioResumen creadoPor = new UsuarioResumen(
                rs.getLong("created_by_id"),
                rs.getString("created_by_codigo"),
                rs.getString("created_by_nombre"));

        Long anuladoPorId = rs.getObject("anulado_por_id", Long.class);
        AnulacionInfo anulacion = null;
        if (anuladoPorId != null) {
            UsuarioResumen anuladoPor = new UsuarioResumen(
                    anuladoPorId,
                    rs.getString("anulado_por_codigo"),
                    rs.getString("anulado_por_nombre"));
            anulacion = new AnulacionInfo(
                    anuladoPor,
                    readBogotaOffsetDateTime(rs, "anulado_en"),
                    rs.getString("motivo_anulacion"));
        }

        return new Egreso(
                id,
                numero,
                nombre,
                valor,
                concepto,
                fecha,
                letras,
                estado,
                creadoPor,
                creadoEn,
                anulacion);
    }

    private static OffsetDateTime toBogotaMicros(OffsetDateTime dateTime) {
        return dateTime.atZoneSameInstant(TimeConfig.BOGOTA_ZONE)
                .toOffsetDateTime()
                .truncatedTo(ChronoUnit.MICROS);
    }

    private static OffsetDateTime readBogotaOffsetDateTime(ResultSet rs, String column) throws SQLException {
        OffsetDateTime raw = rs.getObject(column, OffsetDateTime.class);
        if (raw == null) {
            return null;
        }
        return raw.atZoneSameInstant(TimeConfig.BOGOTA_ZONE).toOffsetDateTime();
    }

    private static EnumMap<EgresoSort, String> buildSortClauses() {
        EnumMap<EgresoSort, String> map = new EnumMap<>(EgresoSort.class);
        map.put(EgresoSort.NUMERO_DESC, "cm.numero DESC");
        map.put(EgresoSort.NUMERO_ASC, "cm.numero ASC");
        map.put(EgresoSort.FECHA_DESC, "cm.fecha DESC, cm.numero DESC");
        map.put(EgresoSort.FECHA_ASC, "cm.fecha ASC, cm.numero DESC");
        map.put(EgresoSort.VALOR_DESC, "cm.valor DESC, cm.numero DESC");
        map.put(EgresoSort.VALOR_ASC, "cm.valor ASC, cm.numero DESC");
        return map;
    }

    private record AggregateRow(long totalElements, BigDecimal totalValorActivo) {}
}
