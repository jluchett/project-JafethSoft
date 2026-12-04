package com.jafethsoft.auth.domain;

import java.util.Arrays;
import java.util.Optional;

/**
 * Catalogo cerrado de roles operativos confirmados en la migracion JafethSoft Web (ADR-003).
 */
public enum RoleCode {

    ADMIN("01", "ADMINISTRADOR", "ROLE_ADMIN"),
    ACCOUNTANT("02", "CONTADOR", "ROLE_ACCOUNTANT"),
    SELLER("03", "VENDEDOR", "ROLE_SELLER");

    private final String codigo;
    private final String nombre;
    private final String authority;

    RoleCode(String codigo, String nombre, String authority) {
        this.codigo = codigo;
        this.nombre = nombre;
        this.authority = authority;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getNombre() {
        return nombre;
    }

    public String getAuthority() {
        return authority;
    }

    public static Optional<RoleCode> fromAuthority(String authority) {
        if (authority == null || authority.isBlank()) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(role -> role.authority.equals(authority))
                .findFirst();
    }

    public static Optional<RoleCode> fromCodigo(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(role -> role.codigo.equals(codigo))
                .findFirst();
    }
}
