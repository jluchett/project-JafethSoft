package com.jafethsoft.auth.application;

import java.util.Objects;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Ejecutor de arranque que invoca {@link AdminBootstrapService#bootstrapIfEmpty()}
 * cuando {@code app.auth.bootstrap.enabled=true} (valor por defecto en dev/prod,
 * deshabilitado en el perfil {@code test} salvo activacion explicita por prueba).
 */
@Component
@ConditionalOnProperty(
        prefix = "app.auth.bootstrap",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true)
public class AdminBootstrapRunner implements ApplicationRunner {

    private final AdminBootstrapService adminBootstrapService;

    public AdminBootstrapRunner(AdminBootstrapService adminBootstrapService) {
        this.adminBootstrapService = Objects.requireNonNull(
                adminBootstrapService,
                "adminBootstrapService no puede ser nulo");
    }

    @Override
    public void run(ApplicationArguments args) {
        adminBootstrapService.bootstrapIfEmpty();
    }
}
