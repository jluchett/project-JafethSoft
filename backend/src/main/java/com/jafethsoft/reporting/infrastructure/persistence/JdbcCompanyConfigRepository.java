package com.jafethsoft.reporting.infrastructure.persistence;

import com.jafethsoft.reporting.domain.CompanyConfigPort;
import com.jafethsoft.reporting.domain.CompanyEmisorConfig;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Adaptador JDBC de solo lectura para la tabla singleton {@code configuracion_empresa} ({@code V1}).
 */
@Repository
public class JdbcCompanyConfigRepository implements CompanyConfigPort {

    private static final String SELECT_PRINCIPAL_SQL = """
            SELECT razon_social,
                   nombre_comercial,
                   nit,
                   regimen_tributario,
                   direccion,
                   ciudad,
                   telefono_principal,
                   telefono_secundario,
                   email,
                   logo_path,
                   formato_papel_egreso
            FROM configuracion_empresa
            WHERE es_principal = TRUE
            """;

    private final JdbcClient jdbcClient;

    public JdbcCompanyConfigRepository(JdbcClient jdbcClient) {
        this.jdbcClient = Objects.requireNonNull(jdbcClient, "jdbcClient no puede ser nulo");
    }

    @Override
    public Optional<CompanyEmisorConfig> findPrincipalConfig() {
        return jdbcClient.sql(SELECT_PRINCIPAL_SQL)
                .query((rs, rowNum) -> new CompanyEmisorConfig(
                        rs.getString("razon_social"),
                        rs.getString("nombre_comercial"),
                        rs.getString("nit"),
                        rs.getString("regimen_tributario"),
                        rs.getString("direccion"),
                        rs.getString("ciudad"),
                        rs.getString("telefono_principal"),
                        rs.getString("telefono_secundario"),
                        rs.getString("email"),
                        rs.getString("logo_path"),
                        rs.getString("formato_papel_egreso")))
                .optional();
    }
}
