package com.jafethsoft.shared.infrastructure.flyway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.Configuration;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

/**
 * Pruebas unitarias de seguridad de configuracion Flyway (DEC-GATE-04 Opcion A y
 * proteccion fail-fast contra borrado accidental fuera de jafethsoft_test).
 */
class FlywaySecurityConfigTest {

    @ParameterizedTest
    @ValueSource(strings = {"application.yml", "application-dev.yml", "application-prod.yml"})
    void nonTestYamlConfigsMustHardcodeCleanDisabledTrueWithoutEnvParam(String yamlFile) throws IOException {
        ClassPathResource resource = new ClassPathResource(yamlFile);
        assertThat(resource.exists()).as("Debe existir %s en classpath", yamlFile).isTrue();

        YamlPropertiesFactoryBean yamlFactory = new YamlPropertiesFactoryBean();
        yamlFactory.setResources(resource);
        Properties properties = yamlFactory.getObject();

        assertThat(properties).isNotNull();
        assertThat(properties.getProperty("spring.flyway.clean-disabled"))
                .as("spring.flyway.clean-disabled debe ser literalmente true en %s", yamlFile)
                .isEqualTo("true");

        String rawContent = resource.getContentAsString(StandardCharsets.UTF_8);
        List<String> cleanDisabledLines = rawContent.lines()
                .filter(line -> line.contains("clean-disabled"))
                .toList();
        assertThat(cleanDisabledLines)
                .as("%s debe declarar clean-disabled explicitamente", yamlFile)
                .isNotEmpty()
                .allSatisfy(line -> {
                    assertThat(line).doesNotContain("${");
                    assertThat(line.trim()).isEqualTo("clean-disabled: true");
                });
    }

    @Test
    void backendResourcesShouldNotContainDuplicatedSqlMigrations() throws IOException {
        Path migrationDir = Path.of("src/main/resources/db/migration");
        if (!Files.exists(Path.of("pom.xml")) && Files.exists(Path.of("backend/pom.xml"))) {
            migrationDir = Path.of("backend/src/main/resources/db/migration");
        }

        if (Files.exists(migrationDir)) {
            try (Stream<Path> walk = Files.walk(migrationDir)) {
                List<Path> sqlFiles = walk
                        .filter(Files::isRegularFile)
                        .filter(path -> path.toString().toLowerCase().endsWith(".sql"))
                        .toList();
                assertThat(sqlFiles)
                        .as("DEC-GATE-04 Opcion A prohibe archivos .sql en backend/src/main/resources/db/migration")
                        .isEmpty();
            }
        }
    }

    @Test
    void validateCleanAllowedShouldAcceptOnlyCleanEnabledWithTestProfileAndAllowedTestDb() {
        assertThatCode(() -> SafeTestFlywayCleanGuard.validateCleanAllowed(
                false, true, SafeTestFlywayCleanGuard.ALLOWED_TEST_DATABASE))
                .doesNotThrowAnyException();
    }

    @Test
    void validateCleanAllowedShouldRejectWhenCleanDisabledIsTrue() {
        assertThatThrownBy(() -> SafeTestFlywayCleanGuard.validateCleanAllowed(
                true, true, SafeTestFlywayCleanGuard.ALLOWED_TEST_DATABASE))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("clean-disabled");
    }

    @Test
    void validateCleanAllowedShouldRejectWhenTestProfileIsNotActive() {
        assertThatThrownBy(() -> SafeTestFlywayCleanGuard.validateCleanAllowed(
                false, false, SafeTestFlywayCleanGuard.ALLOWED_TEST_DATABASE))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("test");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "jafethsoft_dev", "postgres", "jafethsoft_prod", "other_test", "jafethsoft_test2"})
    void validateCleanAllowedShouldRejectAnyDatabaseOtherThanAllowedTestDatabase(String databaseName) {
        assertThatThrownBy(() -> SafeTestFlywayCleanGuard.validateCleanAllowed(false, true, databaseName))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void startupGuardShouldAllowDevAndProdWhenCleanDisabledIsTrue() {
        DataSource dataSource = mock(DataSource.class);
        MockEnvironment devEnv = new MockEnvironment()
                .withProperty(SafeTestFlywayCleanGuard.FLYWAY_CLEAN_DISABLED_PROPERTY, "true");
        devEnv.setActiveProfiles("dev");

        SafeTestFlywayCleanGuard guard = new SafeTestFlywayCleanGuard(dataSource, devEnv);
        assertThatCode(guard::afterPropertiesSet).doesNotThrowAnyException();
        verifyNoInteractions(dataSource);
    }

    @Test
    void startupGuardShouldFailFastWhenCleanDisabledIsFalseOutsideTestProfile() throws Exception {
        DataSource dataSource = mockDataSourceReturningDatabase("jafethsoft_dev");
        MockEnvironment prodEnv = new MockEnvironment()
                .withProperty(SafeTestFlywayCleanGuard.FLYWAY_CLEAN_DISABLED_PROPERTY, "false");
        prodEnv.setActiveProfiles("prod");

        SafeTestFlywayCleanGuard guard = new SafeTestFlywayCleanGuard(dataSource, prodEnv);
        assertThatThrownBy(guard::afterPropertiesSet)
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void cleanAndMigrateTestDatabaseShouldExecuteOnlyWhenGuardPasses() throws Exception {
        DataSource allowedDataSource = mockDataSourceReturningDatabase("jafethsoft_test");
        MockEnvironment testEnv = new MockEnvironment()
                .withProperty(SafeTestFlywayCleanGuard.FLYWAY_CLEAN_DISABLED_PROPERTY, "false");
        testEnv.setActiveProfiles("test");

        Flyway flyway = mock(Flyway.class);
        MigrateResult migrateResult = mock(MigrateResult.class);
        when(flyway.migrate()).thenReturn(migrateResult);

        SafeTestFlywayCleanGuard guard = new SafeTestFlywayCleanGuard(allowedDataSource, testEnv);
        MigrateResult result = guard.cleanAndMigrateTestDatabase(flyway);

        assertThat(result).isSameAs(migrateResult);
        verify(flyway).clean();
        verify(flyway).migrate();
    }

    @Test
    void cleanAndMigrateTestDatabaseShouldNeverInvokeFlywayWhenDatabaseIsNotTest() throws Exception {
        DataSource devDataSource = mockDataSourceReturningDatabase("jafethsoft_dev");
        MockEnvironment testEnv = new MockEnvironment()
                .withProperty(SafeTestFlywayCleanGuard.FLYWAY_CLEAN_DISABLED_PROPERTY, "false");
        testEnv.setActiveProfiles("test");

        Flyway flyway = mock(Flyway.class);

        SafeTestFlywayCleanGuard guard = new SafeTestFlywayCleanGuard(devDataSource, testEnv);
        assertThatThrownBy(() -> guard.cleanAndMigrateTestDatabase(flyway))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("jafethsoft_dev");

        verifyNoInteractions(flyway);
    }

    @Test
    void cleanAndMigrateTestDatabaseShouldBlockWhenFlywayConfiguredDataSourceIsNotTest() throws Exception {
        DataSource primaryTestDataSource = mockDataSourceReturningDatabase("jafethsoft_test");
        DataSource secondaryDevDataSource = mockDataSourceReturningDatabase("jafethsoft_dev");

        MockEnvironment testEnv = new MockEnvironment()
                .withProperty(SafeTestFlywayCleanGuard.FLYWAY_CLEAN_DISABLED_PROPERTY, "false");
        testEnv.setActiveProfiles("test");

        Configuration flywayConfig = mock(Configuration.class);
        when(flywayConfig.getDataSource()).thenReturn(secondaryDevDataSource);

        Flyway flyway = mock(Flyway.class);
        when(flyway.getConfiguration()).thenReturn(flywayConfig);

        SafeTestFlywayCleanGuard guard = new SafeTestFlywayCleanGuard(primaryTestDataSource, testEnv);
        assertThatThrownBy(() -> guard.cleanAndMigrateTestDatabase(flyway))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("jafethsoft_dev");

        verify(flyway, never()).clean();
        verify(flyway, never()).migrate();
    }

    @Test
    void cleanAndMigrateTestDatabaseShouldAllowWhenDistinctFlywayDataSourceAlsoTargetsTestDatabase()
            throws Exception {
        DataSource primaryTestDataSource = mockDataSourceReturningDatabase("jafethsoft_test");
        DataSource secondaryTestDataSource = mockDataSourceReturningDatabase("jafethsoft_test");

        MockEnvironment testEnv = new MockEnvironment()
                .withProperty(SafeTestFlywayCleanGuard.FLYWAY_CLEAN_DISABLED_PROPERTY, "false");
        testEnv.setActiveProfiles("test");

        Configuration flywayConfig = mock(Configuration.class);
        when(flywayConfig.getDataSource()).thenReturn(secondaryTestDataSource);

        Flyway flyway = mock(Flyway.class);
        when(flyway.getConfiguration()).thenReturn(flywayConfig);
        MigrateResult migrateResult = mock(MigrateResult.class);
        when(flyway.migrate()).thenReturn(migrateResult);

        SafeTestFlywayCleanGuard guard = new SafeTestFlywayCleanGuard(primaryTestDataSource, testEnv);
        MigrateResult result = guard.cleanAndMigrateTestDatabase(flyway);

        assertThat(result).isSameAs(migrateResult);
        verify(flyway).clean();
        verify(flyway).migrate();
    }

    @Test
    void testFlywayMigrationConfigMustBeRestrictedStrictlyToTestProfileAndDelegateToGuard() throws Exception {
        Profile classProfile = TestFlywayMigrationConfig.class.getAnnotation(Profile.class);
        assertThat(classProfile)
                .as("TestFlywayMigrationConfig debe estar restringida exclusivamente al perfil 'test'")
                .isNotNull();
        assertThat(classProfile.value()).containsExactly(SafeTestFlywayCleanGuard.REQUIRED_TEST_PROFILE);

        Method strategyMethod = TestFlywayMigrationConfig.class.getMethod(
                "safeTestFlywayMigrationStrategy", SafeTestFlywayCleanGuard.class);
        Profile methodProfile = strategyMethod.getAnnotation(Profile.class);
        assertThat(methodProfile)
                .as("El bean FlywayMigrationStrategy debe estar restringido exclusivamente al perfil 'test'")
                .isNotNull();
        assertThat(methodProfile.value()).containsExactly(SafeTestFlywayCleanGuard.REQUIRED_TEST_PROFILE);

        SafeTestFlywayCleanGuard mockGuard = mock(SafeTestFlywayCleanGuard.class);
        Flyway flyway = mock(Flyway.class);

        TestFlywayMigrationConfig config = new TestFlywayMigrationConfig();
        FlywayMigrationStrategy strategy = config.safeTestFlywayMigrationStrategy(mockGuard);
        strategy.migrate(flyway);

        verify(mockGuard).cleanAndMigrateTestDatabase(flyway);
    }

    private DataSource mockDataSourceReturningDatabase(String databaseName) throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        ResultSet resultSet = mock(ResultSet.class);

        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement("SELECT current_database()")).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(resultSet);
        when(resultSet.next()).thenReturn(true);
        when(resultSet.getString(1)).thenReturn(databaseName);
        return dataSource;
    }
}
