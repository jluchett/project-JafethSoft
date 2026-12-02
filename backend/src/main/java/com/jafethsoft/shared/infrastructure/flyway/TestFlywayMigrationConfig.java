package com.jafethsoft.shared.infrastructure.flyway;

import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Estrategia de migracion Flyway exclusiva del perfil 'test' que delega siempre
 * en SafeTestFlywayCleanGuard para garantizar un esquema limpio y determinista
 * unicamente sobre la base aislada jafethsoft_test. Nunca se activa en dev ni prod.
 */
@Configuration
@Profile(SafeTestFlywayCleanGuard.REQUIRED_TEST_PROFILE)
public class TestFlywayMigrationConfig {

    @Bean
    @Profile(SafeTestFlywayCleanGuard.REQUIRED_TEST_PROFILE)
    public FlywayMigrationStrategy safeTestFlywayMigrationStrategy(
            SafeTestFlywayCleanGuard safeTestFlywayCleanGuard) {
        return safeTestFlywayCleanGuard::cleanAndMigrateTestDatabase;
    }
}
