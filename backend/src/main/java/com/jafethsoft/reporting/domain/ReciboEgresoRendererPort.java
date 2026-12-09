package com.jafethsoft.reporting.domain;

/**
 * Puerto de renderizado PDF para el recibo de egreso de Caja Menor.
 */
public interface ReciboEgresoRendererPort {

    byte[] renderReciboEgresoPdf(
            ReciboEgresoReportData reportData,
            CompanyEmisorConfig emisorConfig,
            String fechaImpresionFormateada);
}
