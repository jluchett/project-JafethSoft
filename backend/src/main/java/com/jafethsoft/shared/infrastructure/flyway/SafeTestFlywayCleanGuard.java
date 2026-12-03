package com.jafethsoft.shared.infrastructure.flyway;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.Configuration;
import org.flywaydb.core.api.output.MigrateResult;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * Guarda de seguridad fail-fast que impide habilitar o ejecutar Flyway clean fuera de la
 * base de datos aislada de pruebas (jafethsoft_test) bajo el perfil Spring 'test'.
 */
@Component
public class SafeTestFlywayCleanGuard implements InitializingBean {

    public static final String ALLOWED_TEST_DATABASE = "jafethsoft_test";
    public static final String REQUIRED_DATABASE_SUFFIX = "_test";
    public static final String REQUIRED_TEST_PROFILE = "test";
    public static final String FLYWAY_CLEAN_DISABLED_PROPERTY = "spring.flyway.clean-disabled";

    private static final String CURRENT_DATABASE_QUERY = "SELECT current_database()";

    private final DataSource dataSource;
    private final Environment environment;

    public SafeTestFlywayCleanGuard(DataSource dataSource, Environment environment) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource no puede ser nulo");
        this.environment = Objects.requireNonNull(environment, "environment no puede ser nulo");
    }

    /**
     * Validacion fail-fast al arrancar el contexto Spring: si spring.flyway.clean-disabled=false,
     * exige que el perfil 'test' este activo y que current_database() sea exactamente jafethsoft_test.
     */
    @Override
    public void afterPropertiesSet() {
        boolean cleanDisabled = environment.getProperty(
                FLYWAY_CLEAN_DISABLED_PROPERTY, Boolean.class, Boolean.TRUE);
        if (!cleanDisabled) {
            assertCleanAllowed(dataSource, environment);
        }
    }

    /**
     * Regla pura y determinista que autoriza Flyway clean unicamente cuando:
     * 1) cleanDisabled es false,
     * 2) el perfil 'test' esta activo, y
     * 3) currentDatabase termina en '_test' y coincide exactamente con 'jafethsoft_test'.
     */
    public static void validateCleanAllowed(
            boolean cleanDisabled,
            boolean testProfileActive,
            String currentDatabase) {

        if (cleanDisabled) {
            throw new IllegalStateException(
                    "Operacion Flyway clean bloqueada: spring.flyway.clean-disabled debe estar en false en perfil test.");
        }
        if (!testProfileActive) {
            throw new IllegalStateException(
                    "Operacion Flyway clean bloqueada: solo esta permitida con el perfil Spring 'test' activo.");
        }
        if (currentDatabase == null || currentDatabase.isBlank()) {
            throw new IllegalStateException(
                    "Operacion Flyway clean bloqueada: no se pudo identificar la base de datos actual.");
        }
        String normalizedDb = currentDatabase.trim();
        if (!normalizedDb.endsWith(REQUIRED_DATABASE_SUFFIX)
                || !ALLOWED_TEST_DATABASE.equals(normalizedDb)) {
            throw new IllegalStateException(
                    "Operacion Flyway clean bloqueada: la base de datos '" + normalizedDb
                            + "' no corresponde a la base de pruebas autorizada '" + ALLOWED_TEST_DATABASE + "'.");
        }
    }

    /**
     * Consulta SELECT current_database() sobre el DataSource configurado y valida
     * todas las precondiciones antes de autorizar una operacion de limpieza Flyway.
     */
    public void assertCleanAllowed(DataSource targetDataSource, Environment targetEnvironment) {
        Objects.requireNonNull(targetDataSource, "targetDataSource no puede ser nulo");
        Objects.requireNonNull(targetEnvironment, "targetEnvironment no puede ser nulo");

        boolean cleanDisabled = targetEnvironment.getProperty(
                FLYWAY_CLEAN_DISABLED_PROPERTY, Boolean.class, Boolean.TRUE);
        boolean testProfileActive = targetEnvironment.acceptsProfiles(Profiles.of(REQUIRED_TEST_PROFILE));
        String currentDatabase = queryCurrentDatabase(targetDataSource);

        validateCleanAllowed(cleanDisabled, testProfileActive, currentDatabase);
    }

    /**
     * Ejecuta flyway.clean() seguido de flyway.migrate() unicamente tras pasar la guarda de seguridad
     * tanto sobre el DataSource principal como sobre el DataSource efectivo configurado en Flyway
     * (defensa en profundidad SEC-E2-01).
     */
    public MigrateResult cleanAndMigrateTestDatabase(Flyway flyway) {
        Objects.requireNonNull(flyway, "flyway no puede ser nulo");
        assertCleanAllowed(dataSource, environment);

        Configuration flywayConfiguration = flyway.getConfiguration();
        if (flywayConfiguration != null) {
            DataSource flywayDataSource = flywayConfiguration.getDataSource();
            if (flywayDataSource != null && flywayDataSource != dataSource) {
                assertCleanAllowed(flywayDataSource, environment);
            }
        }

        flyway.clean();
        return flyway.migrate();
    }

    private String queryCurrentDatabase(DataSource targetDataSource) {
        try (Connection connection = targetDataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(CURRENT_DATABASE_QUERY);
             ResultSet resultSet = statement.executeQuery()) {

            if (resultSet.next()) {
                return resultSet.getString(1);
            }
            return null;
        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "No se pudo consultar SELECT current_database() para validar la guarda Flyway.", ex);
        }
    }
}
