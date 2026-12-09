package com.jafethsoft.reporting.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.jafethsoft.reporting.domain.CompanyConfigPort;
import com.jafethsoft.reporting.domain.CompanyEmisorConfig;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Prueba de integracion real contra PostgreSQL 16.3 ({@code jafethsoft_test}) verificando la lectura
 * del registro singleton {@code configuracion_empresa} sembrado por {@code V1} sin cambios de esquema.
 */
@SpringBootTest
@ActiveProfiles("test")
class CompanyConfigPersistenceIT {

    @Autowired
    private CompanyConfigPort companyConfigPort;

    @Test
    void findPrincipalConfigShouldReadSeededSingletonRowFromV1() {
        Optional<CompanyEmisorConfig> configOpt = companyConfigPort.findPrincipalConfig();

        assertThat(configOpt).isPresent();
        CompanyEmisorConfig config = configOpt.get();
        assertThat(config.razonSocial()).isNotBlank();
        assertThat(config.nit()).isNotBlank();
        assertThat(config.regimenTributario()).isNotBlank();
        assertThat(config.direccion()).isNotBlank();
        assertThat(config.ciudad()).isNotBlank();
        assertThat(config.telefonoPrincipal()).isNotBlank();
        assertThat(config.formatoPapelEgreso()).isEqualTo("CARTA");
    }
}
