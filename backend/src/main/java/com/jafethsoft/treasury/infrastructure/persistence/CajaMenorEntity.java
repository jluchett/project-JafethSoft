package com.jafethsoft.treasury.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Entidad JPA alineada 1:1 con la tabla {@code caja_menor} de {@code V2__create_caja_menor.sql}
 * para validacion de esquema Hibernate 7 ({@code ddl-auto=validate}).
 *
 * <p>No define relaciones {@code @ManyToOne} hacia {@code auth.infrastructure} ni setters publicos
 * sobre los 9 campos inmutables (ADR-001, ADR-003).</p>
 */
@Entity
@Table(name = "caja_menor")
public class CajaMenorEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "numero", nullable = false, unique = true, updatable = false)
    private Long numero;

    @Column(name = "nombre", nullable = false, length = 255, updatable = false)
    private String nombre;

    @Column(name = "valor", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal valor;

    @Column(name = "concepto", nullable = false, length = 255, updatable = false)
    private String concepto;

    @Column(name = "fecha", nullable = false, updatable = false)
    private Instant fecha;

    @Column(name = "letras", nullable = false, length = 255, updatable = false)
    private String letras;

    @Column(name = "estado", nullable = false, length = 20)
    private String estado;

    @Column(name = "created_by", nullable = false, updatable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "anulado_por")
    private Long anuladoPor;

    @Column(name = "anulado_en")
    private Instant anuladoEn;

    @Column(name = "motivo_anulacion", length = 500)
    private String motivoAnulacion;

    protected CajaMenorEntity() {
        // Requerido por JPA
    }

    public Long getId() {
        return id;
    }

    public Long getNumero() {
        return numero;
    }

    public String getNombre() {
        return nombre;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public String getConcepto() {
        return concepto;
    }

    public Instant getFecha() {
        return fecha;
    }

    public String getLetras() {
        return letras;
    }

    public String getEstado() {
        return estado;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Long getAnuladoPor() {
        return anuladoPor;
    }

    public Instant getAnuladoEn() {
        return anuladoEn;
    }

    public String getMotivoAnulacion() {
        return motivoAnulacion;
    }
}
