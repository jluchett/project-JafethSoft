package com.jafethsoft.auth.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Entidad JPA alineada 1:1 con la tabla {@code perfiles} de {@code V1__init_security_and_company.sql}.
 */
@Entity
@Table(name = "perfiles")
public class PerfilEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo", nullable = false, unique = true, length = 10)
    private String codigo;

    @Column(name = "nombre", nullable = false, unique = true, length = 50)
    private String nombre;

    @Column(name = "authority", nullable = false, unique = true, length = 30)
    private String authority;

    @Column(name = "descripcion", nullable = false, length = 255)
    private String descripcion;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected PerfilEntity() {
        // Requerido por JPA
    }

    public Long getId() {
        return id;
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

    public String getDescripcion() {
        return descripcion;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
