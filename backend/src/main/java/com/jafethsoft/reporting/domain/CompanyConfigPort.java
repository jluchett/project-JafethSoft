package com.jafethsoft.reporting.domain;

import java.util.Optional;

/**
 * Puerto de lectura de la configuracion singleton del emisor ({@code configuracion_empresa}).
 */
public interface CompanyConfigPort {

    Optional<CompanyEmisorConfig> findPrincipalConfig();
}
