package com.jafethsoft.auth.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositorio Spring Data JPA sobre el catalogo cerrado {@code perfiles}.
 */
public interface JpaPerfilRepository extends JpaRepository<PerfilEntity, Long> {

    Optional<PerfilEntity> findByAuthority(String authority);

    Optional<PerfilEntity> findByCodigo(String codigo);

    List<PerfilEntity> findAllByOrderByCodigoAsc();
}
