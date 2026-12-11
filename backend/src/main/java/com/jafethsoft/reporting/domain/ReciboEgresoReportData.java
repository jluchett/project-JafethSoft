package com.jafethsoft.reporting.domain;

import com.jafethsoft.shared.domain.exception.ValidationDomainException;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Modelo inmutable de datos para el llenado de la plantilla {@code recibo_egreso.jrxml}.
 * Expone getters estandar JavaBean ({@code getXxx()}) requeridos por {@code JRBeanCollectionDataSource}
 * y garantiza integridad de campos obligatorios (especialmente auditoria completa en estado ANULADO).
 */
public final class ReciboEgresoReportData {

    private final Long numero;
    private final String numeroFormateado;
    private final String fechaFormateada;
    private final String beneficiarioNombre;
    private final BigDecimal valor;
    private final String valorFormateado;
    private final String concepto;
    private final String valorEnLetras;
    private final String estado;
    private final Boolean anulado;
    private final String creadoPorUsuario;
    private final String fechaCreacionFormateada;
    private final String anuladoPorUsuario;
    private final String fechaAnulacion;
    private final String horaAnulacion;
    private final String motivoAnulacion;

    public ReciboEgresoReportData(
            Long numero,
            String numeroFormateado,
            String fechaFormateada,
            String beneficiarioNombre,
            BigDecimal valor,
            String valorFormateado,
            String concepto,
            String valorEnLetras,
            String estado,
            boolean anulado,
            String creadoPorUsuario,
            String fechaCreacionFormateada,
            String anuladoPorUsuario,
            String fechaAnulacion,
            String horaAnulacion,
            String motivoAnulacion) {
        if (numero == null || numero <= 0L) {
            throw new ValidationDomainException("numero", "El número del recibo debe ser mayor que cero.");
        }
        this.numero = numero;
        this.numeroFormateado = requireNonBlank("numeroFormateado", numeroFormateado);
        this.fechaFormateada = requireNonBlank("fechaFormateada", fechaFormateada);
        this.beneficiarioNombre = requireNonBlank("beneficiarioNombre", beneficiarioNombre);
        if (valor == null) {
            throw new ValidationDomainException("valor", "El valor del recibo es obligatorio.");
        }
        this.valor = valor;
        this.valorFormateado = requireNonBlank("valorFormateado", valorFormateado);
        this.concepto = requireNonBlank("concepto", concepto);
        this.valorEnLetras = requireNonBlank("valorEnLetras", valorEnLetras);
        this.estado = requireNonBlank("estado", estado);
        this.anulado = anulado;
        this.creadoPorUsuario = requireNonBlank("creadoPorUsuario", creadoPorUsuario);
        this.fechaCreacionFormateada = requireNonBlank("fechaCreacionFormateada", fechaCreacionFormateada);

        if (anulado) {
            this.anuladoPorUsuario = requireNonBlank("anuladoPorUsuario", anuladoPorUsuario);
            this.fechaAnulacion = requireNonBlank("fechaAnulacion", fechaAnulacion);
            this.horaAnulacion = requireNonBlank("horaAnulacion", horaAnulacion);
            this.motivoAnulacion = requireNonBlank("motivoAnulacion", motivoAnulacion);
        } else {
            this.anuladoPorUsuario = null;
            this.fechaAnulacion = null;
            this.horaAnulacion = null;
            this.motivoAnulacion = null;
        }
    }

    public Long getNumero() {
        return numero;
    }

    public String getNumeroFormateado() {
        return numeroFormateado;
    }

    public String getFechaFormateada() {
        return fechaFormateada;
    }

    public String getBeneficiarioNombre() {
        return beneficiarioNombre;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public String getValorFormateado() {
        return valorFormateado;
    }

    public String getConcepto() {
        return concepto;
    }

    public String getValorEnLetras() {
        return valorEnLetras;
    }

    public String getEstado() {
        return estado;
    }

    public Boolean getAnulado() {
        return anulado;
    }

    public String getCreadoPorUsuario() {
        return creadoPorUsuario;
    }

    public String getFechaCreacionFormateada() {
        return fechaCreacionFormateada;
    }

    public String getAnuladoPorUsuario() {
        return anuladoPorUsuario;
    }

    public String getFechaAnulacion() {
        return fechaAnulacion;
    }

    public String getHoraAnulacion() {
        return horaAnulacion;
    }

    public String getMotivoAnulacion() {
        return motivoAnulacion;
    }

    private static String requireNonBlank(String field, String value) {
        if (value == null || value.isBlank()) {
            throw new ValidationDomainException(field, "El campo " + field + " del reporte es obligatorio.");
        }
        return value.strip();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ReciboEgresoReportData that)) {
            return false;
        }
        return Objects.equals(numero, that.numero)
                && Objects.equals(numeroFormateado, that.numeroFormateado)
                && Objects.equals(fechaFormateada, that.fechaFormateada)
                && Objects.equals(beneficiarioNombre, that.beneficiarioNombre)
                && Objects.equals(valor, that.valor)
                && Objects.equals(valorFormateado, that.valorFormateado)
                && Objects.equals(concepto, that.concepto)
                && Objects.equals(valorEnLetras, that.valorEnLetras)
                && Objects.equals(estado, that.estado)
                && Objects.equals(anulado, that.anulado)
                && Objects.equals(creadoPorUsuario, that.creadoPorUsuario)
                && Objects.equals(fechaCreacionFormateada, that.fechaCreacionFormateada)
                && Objects.equals(anuladoPorUsuario, that.anuladoPorUsuario)
                && Objects.equals(fechaAnulacion, that.fechaAnulacion)
                && Objects.equals(horaAnulacion, that.horaAnulacion)
                && Objects.equals(motivoAnulacion, that.motivoAnulacion);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                numero,
                numeroFormateado,
                fechaFormateada,
                beneficiarioNombre,
                valor,
                valorFormateado,
                concepto,
                valorEnLetras,
                estado,
                anulado,
                creadoPorUsuario,
                fechaCreacionFormateada,
                anuladoPorUsuario,
                fechaAnulacion,
                horaAnulacion,
                motivoAnulacion);
    }
}
