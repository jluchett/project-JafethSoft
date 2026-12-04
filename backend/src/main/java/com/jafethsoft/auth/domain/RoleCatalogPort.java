package com.jafethsoft.auth.domain;

import java.util.List;
import java.util.Optional;

/**
 * Puerto de dominio de solo lectura sobre el catalogo cerrado de perfiles ({@code perfiles}).
 */
public interface RoleCatalogPort {

    Optional<RoleInfo> findRoleByAuthority(String authority);

    Optional<RoleInfo> findRoleByCodigo(String codigo);

    List<RoleInfo> findAllRoles();
}
