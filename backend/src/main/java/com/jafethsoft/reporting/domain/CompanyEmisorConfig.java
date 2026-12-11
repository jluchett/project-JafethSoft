package com.jafethsoft.reporting.domain;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;

/**
 * Configuracion inmutable del emisor leida desde la tabla singleton {@code configuracion_empresa}
 * para parametrizar los reportes PDF sin hardcodear datos comerciales ni tributarios (ADR-004).
 */
public record CompanyEmisorConfig(
        String razonSocial,
        String nombreComercial,
        String nit,
        String regimenTributario,
        String direccion,
        String ciudad,
        String telefonoPrincipal,
        String telefonoSecundario,
        String email,
        String logoPath,
        String formatoPapelEgreso) {

    public CompanyEmisorConfig {
        razonSocial = requireNonBlank("razonSocial", razonSocial);
        nombreComercial = normalizeOptional(nombreComercial);
        nit = requireNonBlank("nit", nit);
        regimenTributario = requireNonBlank("regimenTributario", regimenTributario);
        direccion = requireNonBlank("direccion", direccion);
        ciudad = requireNonBlank("ciudad", ciudad);
        telefonoPrincipal = requireNonBlank("telefonoPrincipal", telefonoPrincipal);
        telefonoSecundario = normalizeOptional(telefonoSecundario);
        email = normalizeOptional(email);
        logoPath = normalizeOptional(logoPath);
        formatoPapelEgreso = requireNonBlank("formatoPapelEgreso", formatoPapelEgreso);
    }

    public String displayName() {
        return nombreComercial != null ? nombreComercial : razonSocial;
    }

    public String telefonosFormateados() {
        if (telefonoSecundario == null) {
            return telefonoPrincipal;
        }
        return telefonoPrincipal + " / " + telefonoSecundario;
    }

    private static String requireNonBlank(String field, String value) {
        if (value == null || value.isBlank()) {
            throw new ValidationDomainException(field, "El campo " + field + " del emisor es obligatorio.");
        }
        return value.strip();
    }

    private static String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.strip();
    }
}
